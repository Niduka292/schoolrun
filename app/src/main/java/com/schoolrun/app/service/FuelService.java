package com.schoolrun.app.service;

import com.schoolrun.app.dto.FuelDtos.*;
import com.schoolrun.app.exception.BadRequestException;
import com.schoolrun.app.exception.ResourceNotFoundException;
import com.schoolrun.app.model.FuelRecord;
import com.schoolrun.app.model.Vehicle;
import com.schoolrun.app.repository.FuelRecordRepository;
import com.schoolrun.app.security.CustomUserDetails;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class FuelService {

    private static final Logger log = LoggerFactory.getLogger(FuelService.class);
    private static final BigDecimal TANK_OVERFILL_TOLERANCE = new BigDecimal("1.15");

    private final FuelRecordRepository fuelRecordRepository;
    private final VehicleService vehicleService;

    public FuelService(FuelRecordRepository fuelRecordRepository, VehicleService vehicleService) {
        this.fuelRecordRepository = fuelRecordRepository;
        this.vehicleService = vehicleService;
    }

    @Transactional
    public FuelRecordResponse createFuelRecord(
            Long vehicleId,
            CreateFuelRecordRequest request,
            CustomUserDetails currentUser
    ) {
        Vehicle vehicle = vehicleService.findVehicleOrThrow(vehicleId);
        vehicleService.ensureCanOperateVehicle(vehicle, currentUser);

        validateFuelQuantity(vehicle, request.fuelAddedLitres());
        validateOdometerConsistency(
                vehicleId,
                null,
                request.recordedAt(),
                request.odometerReading(),
                Boolean.TRUE.equals(request.odometerReplacementOverride()),
                currentUser.getUserId()
        );

        FuelRecord record = new FuelRecord();
        record.setVehicle(vehicle);
        record.setRecordedAt(request.recordedAt());
        record.setFuelAddedLitres(request.fuelAddedLitres());
        record.setOdometerReading(request.odometerReading());
        record.setFullTank(request.fullTank());

        FuelRecord saved = fuelRecordRepository.save(record);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<FuelRecordResponse> getFuelRecords(Long vehicleId, CustomUserDetails currentUser) {
        Vehicle vehicle = vehicleService.findVehicleOrThrow(vehicleId);
        vehicleService.ensureCanOperateVehicle(vehicle, currentUser);
        return fuelRecordRepository.findByVehicle_VehicleIdOrderByRecordedAtDesc(vehicleId).stream()
                .map(FuelService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public FuelRecordResponse getFuelRecordById(Long vehicleId, Long fuelRecordId, CustomUserDetails currentUser) {
        Vehicle vehicle = vehicleService.findVehicleOrThrow(vehicleId);
        vehicleService.ensureCanOperateVehicle(vehicle, currentUser);
        FuelRecord record = findFuelRecordForVehicleOrThrow(vehicleId, fuelRecordId);
        return toResponse(record);
    }

    @Transactional
    public FuelRecordResponse updateFuelRecord(
            Long vehicleId,
            Long fuelRecordId,
            UpdateFuelRecordRequest request,
            CustomUserDetails currentUser
    ) {
        Vehicle vehicle = vehicleService.findVehicleOrThrow(vehicleId);
        vehicleService.ensureCanOperateVehicle(vehicle, currentUser);
        FuelRecord record = findFuelRecordForVehicleOrThrow(vehicleId, fuelRecordId);

        LocalDateTime newRecordedAt = request.recordedAt() != null ? request.recordedAt() : record.getRecordedAt();
        BigDecimal newFuel = request.fuelAddedLitres() != null ? request.fuelAddedLitres() : record.getFuelAddedLitres();
        BigDecimal newOdometer = request.odometerReading() != null ? request.odometerReading() : record.getOdometerReading();

        validateFuelQuantity(vehicle, newFuel);
        validateOdometerConsistency(
                vehicleId,
                fuelRecordId,
                newRecordedAt,
                newOdometer,
                Boolean.TRUE.equals(request.odometerReplacementOverride()),
                currentUser.getUserId()
        );

        record.setRecordedAt(newRecordedAt);
        record.setFuelAddedLitres(newFuel);
        record.setOdometerReading(newOdometer);
        if (request.fullTank() != null) {
            record.setFullTank(request.fullTank());
        }

        FuelRecord saved = fuelRecordRepository.save(record);
        return toResponse(saved);
    }

    /**
     * Computes descriptive fuel summary from recorded observations (FR-075, FR-076, FR-077).
     * Strictly observational & calculated — no ML predictions.
     */
    @Transactional(readOnly = true)
    public FuelSummaryResponse getFuelSummary(Long vehicleId, CustomUserDetails currentUser) {
        Vehicle vehicle = vehicleService.findVehicleOrThrow(vehicleId);
        vehicleService.ensureCanOperateVehicle(vehicle, currentUser);

        List<FuelRecord> chronological = fuelRecordRepository.findByVehicle_VehicleIdOrderByRecordedAtAsc(vehicleId);
        if (chronological.isEmpty()) {
            return new FuelSummaryResponse(
                    vehicleId,
                    vehicle.getRegistrationNumber(),
                    0,
                    0,
                    BigDecimal.ZERO,
                    null,
                    BigDecimal.ZERO,
                    null,
                    vehicle.getBaselineFuelEfficiency(),
                    "BASELINE_ONLY",
                    "No refuelling records have been logged yet. Showing vehicle baseline efficiency only."
            );
        }

        BigDecimal totalObservedFuel = chronological.stream()
                .map(FuelRecord::getFuelAddedLitres)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal firstOdometer = chronological.get(0).getOdometerReading();
        BigDecimal latestOdometer = chronological.get(chronological.size() - 1).getOdometerReading();
        BigDecimal totalObservedDistance = latestOdometer.compareTo(firstOdometer) >= 0
                ? latestOdometer.subtract(firstOdometer)
                : BigDecimal.ZERO;

        // FR-076: Calculate efficiency using full-tank-to-full-tank intervals
        int intervalsUsed = 0;
        BigDecimal intervalDistanceSum = BigDecimal.ZERO;
        BigDecimal intervalFuelSum = BigDecimal.ZERO;

        BigDecimal lastFullOdometer = null;
        BigDecimal fuelSinceLastFull = BigDecimal.ZERO;

        for (FuelRecord rec : chronological) {
            if (lastFullOdometer != null) {
                fuelSinceLastFull = fuelSinceLastFull.add(rec.getFuelAddedLitres());
                if (rec.isFullTank()) {
                    BigDecimal deltaKm = rec.getOdometerReading().subtract(lastFullOdometer);
                    if (deltaKm.compareTo(BigDecimal.ZERO) > 0 && fuelSinceLastFull.compareTo(BigDecimal.ZERO) > 0) {
                        intervalDistanceSum = intervalDistanceSum.add(deltaKm);
                        intervalFuelSum = intervalFuelSum.add(fuelSinceLastFull);
                        intervalsUsed++;
                    }
                    lastFullOdometer = rec.getOdometerReading();
                    fuelSinceLastFull = BigDecimal.ZERO;
                }
            } else if (rec.isFullTank()) {
                lastFullOdometer = rec.getOdometerReading();
                fuelSinceLastFull = BigDecimal.ZERO;
            }
        }

        BigDecimal calculatedKmPerLitre = null;
        String basis;
        String limitationNote;

        if (intervalsUsed > 0 && intervalFuelSum.compareTo(BigDecimal.ZERO) > 0) {
            calculatedKmPerLitre = intervalDistanceSum.divide(intervalFuelSum, 2, RoundingMode.HALF_UP);
            basis = "FULL_TANK_INTERVALS";
            limitationNote = "Calculated from " + intervalsUsed
                    + " observed full-tank-to-full-tank interval(s). Values are derived from logged odometer and refuelling entries, not live fuel sensors.";
        } else {
            basis = "INSUFFICIENT_FULL_TANK_DATA";
            limitationNote = "At least two full-tank refuelling records with increasing odometer readings are needed to calculate observed fuel efficiency. Partial fills alone cannot determine exact consumption.";
        }

        return new FuelSummaryResponse(
                vehicleId,
                vehicle.getRegistrationNumber(),
                chronological.size(),
                intervalsUsed,
                totalObservedFuel.setScale(2, RoundingMode.HALF_UP),
                latestOdometer.setScale(2, RoundingMode.HALF_UP),
                totalObservedDistance.setScale(2, RoundingMode.HALF_UP),
                calculatedKmPerLitre,
                vehicle.getBaselineFuelEfficiency(),
                basis,
                limitationNote
        );
    }

    private void validateFuelQuantity(Vehicle vehicle, BigDecimal litres) {
        if (litres == null || litres.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Fuel quantity must be positive.");
        }
        if (vehicle.getTankCapacity() != null) {
            BigDecimal maxAllowed = vehicle.getTankCapacity().multiply(TANK_OVERFILL_TOLERANCE);
            if (litres.compareTo(maxAllowed) > 0) {
                throw new BadRequestException("Fuel quantity (" + litres + " L) exceeds vehicle tank capacity (" + vehicle.getTankCapacity() + " L).");
            }
        }
    }

    private void validateOdometerConsistency(
            Long vehicleId,
            Long excludeRecordId,
            LocalDateTime recordedAt,
            BigDecimal odometerReading,
            boolean overrideAllowed,
            Long userId
    ) {
        List<FuelRecord> existing = fuelRecordRepository.findByVehicle_VehicleIdOrderByRecordedAtAsc(vehicleId);
        FuelRecord previous = null;
        for (FuelRecord rec : existing) {
            if (excludeRecordId != null && rec.getFuelRecordId().equals(excludeRecordId)) {
                continue;
            }
            if (!rec.getRecordedAt().isAfter(recordedAt)) {
                previous = rec;
            }
        }

        if (previous != null && odometerReading.compareTo(previous.getOdometerReading()) < 0) {
            if (!overrideAllowed) {
                throw new BadRequestException(
                        "Odometer reading (" + odometerReading + ") is lower than the previous recorded reading ("
                                + previous.getOdometerReading() + "). Provide odometerReplacementOverride=true if an odometer replacement or correction occurred."
                );
            }
            log.warn("AUDIT_FUEL_ODOMETER_OVERRIDE vehicleId={} userId={} previousOdometer={} newOdometer={}",
                    vehicleId, userId, previous.getOdometerReading(), odometerReading);
        }
    }

    private FuelRecord findFuelRecordForVehicleOrThrow(Long vehicleId, Long fuelRecordId) {
        FuelRecord record = fuelRecordRepository.findById(fuelRecordId)
                .orElseThrow(() -> new ResourceNotFoundException("Fuel record not found: " + fuelRecordId));
        if (!record.getVehicle().getVehicleId().equals(vehicleId)) {
            throw new ResourceNotFoundException("Fuel record " + fuelRecordId + " does not belong to vehicle " + vehicleId);
        }
        return record;
    }

    private static FuelRecordResponse toResponse(FuelRecord record) {
        return new FuelRecordResponse(
                record.getFuelRecordId(),
                record.getVehicle().getVehicleId(),
                record.getRecordedAt(),
                record.getFuelAddedLitres(),
                record.getOdometerReading(),
                record.isFullTank()
        );
    }
}
