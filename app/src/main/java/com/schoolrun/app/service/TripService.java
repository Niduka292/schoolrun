package com.schoolrun.app.service;

import com.schoolrun.app.dto.RouteDtos.*;
import com.schoolrun.app.dto.TripDtos.*;
import com.schoolrun.app.enums.*;
import com.schoolrun.app.exception.BadRequestException;
import com.schoolrun.app.exception.ConflictException;
import com.schoolrun.app.exception.ResourceNotFoundException;
import com.schoolrun.app.model.*;
import com.schoolrun.app.repository.*;
import com.schoolrun.app.security.CustomUserDetails;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

@Service
public class TripService {

    private static final Logger log = LoggerFactory.getLogger(TripService.class);

    private final TripRepository tripRepository;
    private final TripStopRepository tripStopRepository;
    private final TripPassengerRepository tripPassengerRepository;
    private final VehicleService vehicleService;
    private final RouteService routeService;
    private final UserRepository userRepository;
    private final PassengerProfileRepository passengerProfileRepository;
    private final SchoolRepository schoolRepository;
    private final VehiclePassengerRepository vehiclePassengerRepository;
    private final VehicleSchoolRepository vehicleSchoolRepository;

    public TripService(
            TripRepository tripRepository,
            TripStopRepository tripStopRepository,
            TripPassengerRepository tripPassengerRepository,
            VehicleService vehicleService,
            RouteService routeService,
            UserRepository userRepository,
            PassengerProfileRepository passengerProfileRepository,
            SchoolRepository schoolRepository,
            VehiclePassengerRepository vehiclePassengerRepository,
            VehicleSchoolRepository vehicleSchoolRepository
    ) {
        this.tripRepository = tripRepository;
        this.tripStopRepository = tripStopRepository;
        this.tripPassengerRepository = tripPassengerRepository;
        this.vehicleService = vehicleService;
        this.routeService = routeService;
        this.userRepository = userRepository;
        this.passengerProfileRepository = passengerProfileRepository;
        this.schoolRepository = schoolRepository;
        this.vehiclePassengerRepository = vehiclePassengerRepository;
        this.vehicleSchoolRepository = vehicleSchoolRepository;
    }

    /**
     * Explicit trip confirmation (FR-052, FR-053, FR-054, FR-055).
     * Persists the Trip, its immutable-in-practice TripStop snapshot, and TripPassenger records in one transaction.
     */
    @Transactional
    public TripResponse confirmTrip(Long vehicleId, ConfirmTripRequest request, CustomUserDetails currentUser) {
        Vehicle vehicle = vehicleService.findVehicleOrThrow(vehicleId);
        vehicleService.ensureCanOperateVehicle(vehicle, currentUser);

        if (vehicle.getStatus() != VehicleStatus.ACTIVE) {
            throw new BadRequestException("Cannot confirm a trip for a non-active vehicle.");
        }

        boolean activeDuplicate = tripRepository
                .findByVehicle_VehicleIdAndTripDateAndTripType(vehicleId, request.tripDate(), request.tripType())
                .stream()
                .anyMatch(t -> t.getStatus() == TripStatus.CONFIRMED || t.getStatus() == TripStatus.IN_PROGRESS);
        if (activeDuplicate) {
            throw new ConflictException("An active or confirmed trip already exists for this vehicle, date, and trip type.");
        }

        User driver = userRepository.findById(currentUser.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver user not found."));

        ValidatedPlan validated = validateAndEstimatePlan(vehicle, request);

        Trip trip = new Trip();
        trip.setVehicle(vehicle);
        trip.setDriver(driver);
        trip.setTripDate(request.tripDate());
        trip.setTripType(request.tripType());
        trip.setStatus(TripStatus.CONFIRMED);
        trip.setPlannedStartTime(validated.plannedStartTime());
        trip.setEstimatedDistance(validated.estimate().totalDistanceKm());
        trip.setEstimatedDurationMinutes(validated.estimate().totalDurationMinutes());
        if (vehicle.getBaselineFuelEfficiency() != null
                && vehicle.getBaselineFuelEfficiency().compareTo(BigDecimal.ZERO) > 0
                && validated.estimate().totalDistanceKm() != null) {
            trip.setEstimatedFuelConsumption(
                    validated.estimate().totalDistanceKm()
                            .divide(vehicle.getBaselineFuelEfficiency(), 2, RoundingMode.HALF_UP)
            );
        }
        trip.setConfirmedAt(LocalDateTime.now());

        Trip savedTrip = tripRepository.save(trip);
        persistStopsAndPassengers(savedTrip, validated);

        log.info("AUDIT_TRIP confirmed tripId={} vehicleId={} driverId={} date={} type={} stops={} passengers={}",
                savedTrip.getTripId(), vehicleId, driver.getUserId(), request.tripDate(), request.tripType(),
                validated.orderedStops().size(), validated.uniquePassengers().size());

        return toTripResponse(savedTrip);
    }

    /**
     * Explicit driver-approved adjustment to a CONFIRMED trip (FR-038, FR-059).
     * Preserves original confirmedAt timestamp and logs an explicit audit entry.
     */
    @Transactional
    public TripResponse adjustConfirmedTrip(Long tripId, ConfirmTripRequest request, CustomUserDetails currentUser) {
        Trip trip = findTripOrThrow(tripId);
        vehicleService.ensureCanOperateVehicle(trip.getVehicle(), currentUser);

        if (trip.getStatus() != TripStatus.CONFIRMED) {
            throw new BadRequestException("Only CONFIRMED trips can be adjusted before departure.");
        }

        ValidatedPlan validated = validateAndEstimatePlan(trip.getVehicle(), request);

        List<TripStop> existingStops = tripStopRepository.findByTrip_TripIdOrderBySequenceNumberAsc(tripId);
        List<TripPassenger> existingPassengers = tripPassengerRepository.findByTrip_TripId(tripId);
        tripStopRepository.deleteAll(existingStops);
        tripPassengerRepository.deleteAll(existingPassengers);
        tripStopRepository.flush();
        tripPassengerRepository.flush();

        trip.setPlannedStartTime(validated.plannedStartTime());
        trip.setEstimatedDistance(validated.estimate().totalDistanceKm());
        trip.setEstimatedDurationMinutes(validated.estimate().totalDurationMinutes());
        Trip saved = tripRepository.save(trip);

        persistStopsAndPassengers(saved, validated);

        log.info("AUDIT_TRIP_ADJUSTMENT tripId={} adjustedByUserId={} originalConfirmedAt={} newStopCount={} newPassengerCount={}",
                tripId, currentUser.getUserId(), trip.getConfirmedAt(),
                validated.orderedStops().size(), validated.uniquePassengers().size());

        return toTripResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<TripResponse> getTripsForVehicle(Long vehicleId, CustomUserDetails currentUser) {
        Vehicle vehicle = vehicleService.findVehicleOrThrow(vehicleId);
        vehicleService.ensureCanOperateVehicle(vehicle, currentUser);
        return tripRepository.findByVehicle_VehicleId(vehicleId).stream()
                .sorted(Comparator.comparing(Trip::getTripDate).reversed()
                        .thenComparing(Trip::getTripId, Comparator.reverseOrder()))
                .map(this::toTripResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public TripResponse getTripById(Long tripId, CustomUserDetails currentUser) {
        Trip trip = findTripOrThrow(tripId);
        vehicleService.ensureCanOperateVehicle(trip.getVehicle(), currentUser);
        return toTripResponse(trip);
    }

    @Transactional
    public TripResponse startTrip(Long tripId, CustomUserDetails currentUser) {
        Trip trip = findTripOrThrow(tripId);
        vehicleService.ensureCanOperateVehicle(trip.getVehicle(), currentUser);

        if (trip.getStatus() != TripStatus.CONFIRMED) {
            throw new BadRequestException("Only a CONFIRMED trip can be started. Current status: " + trip.getStatus());
        }

        trip.setStatus(TripStatus.IN_PROGRESS);
        trip.setActualStartTime(LocalDateTime.now());
        Trip saved = tripRepository.save(trip);
        log.info("AUDIT_TRIP started tripId={} userId={}", tripId, currentUser.getUserId());
        return toTripResponse(saved);
    }

    @Transactional
    public TripResponse completeTrip(Long tripId, CompleteTripRequest request, CustomUserDetails currentUser) {
        Trip trip = findTripOrThrow(tripId);
        vehicleService.ensureCanOperateVehicle(trip.getVehicle(), currentUser);

        if (trip.getStatus() != TripStatus.IN_PROGRESS) {
            throw new BadRequestException("Only an IN_PROGRESS trip can be completed. Current status: " + trip.getStatus());
        }

        LocalDateTime now = LocalDateTime.now();
        trip.setStatus(TripStatus.COMPLETED);
        trip.setActualEndTime(now);
        if (trip.getActualStartTime() != null) {
            long mins = Math.max(1, Duration.between(trip.getActualStartTime(), now).toMinutes());
            trip.setActualDurationMinutes((int) mins);
        }
        if (request != null) {
            if (request.actualDistance() != null) {
                trip.setActualDistance(request.actualDistance());
            }
            if (request.actualFuelConsumption() != null) {
                trip.setActualFuelConsumption(request.actualFuelConsumption());
            }
        }

        Trip saved = tripRepository.save(trip);
        log.info("AUDIT_TRIP completed tripId={} userId={}", tripId, currentUser.getUserId());
        return toTripResponse(saved);
    }

    @Transactional
    public TripResponse cancelTrip(Long tripId, CustomUserDetails currentUser) {
        Trip trip = findTripOrThrow(tripId);
        vehicleService.ensureCanOperateVehicle(trip.getVehicle(), currentUser);

        // FR-057, FR-058: Valid transition is CONFIRMED -> CANCELLED; completed/cancelled trips cannot transition
        if (trip.getStatus() != TripStatus.CONFIRMED) {
            throw new BadRequestException("Only a CONFIRMED trip can be cancelled. Current status: " + trip.getStatus());
        }

        trip.setStatus(TripStatus.CANCELLED);
        Trip saved = tripRepository.save(trip);

        // Mark expected trip passengers as cancelled
        List<TripPassenger> passengers = tripPassengerRepository.findByTrip_TripId(tripId);
        for (TripPassenger tp : passengers) {
            if (tp.getTravelStatus() == PassengerTripStatus.EXPECTED) {
                tp.setTravelStatus(PassengerTripStatus.CANCELLED);
                tripPassengerRepository.save(tp);
            }
        }

        log.info("AUDIT_TRIP cancelled tripId={} userId={}", tripId, currentUser.getUserId());
        return toTripResponse(saved);
    }

    @Transactional
    public TripStopResponse updateTripStopStatus(
            Long tripId,
            Long tripStopId,
            UpdateTripStopStatusRequest request,
            CustomUserDetails currentUser
    ) {
        Trip trip = findTripOrThrow(tripId);
        vehicleService.ensureCanOperateVehicle(trip.getVehicle(), currentUser);

        if (trip.getStatus() != TripStatus.IN_PROGRESS) {
            throw new BadRequestException("Stop statuses can only be updated while a trip is IN_PROGRESS.");
        }

        TripStop stop = tripStopRepository.findById(tripStopId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip stop not found: " + tripStopId));
        if (!stop.getTrip().getTripId().equals(tripId)) {
            throw new ResourceNotFoundException("Trip stop does not belong to trip " + tripId);
        }

        stop.setStatus(request.status());
        if ((request.status() == StopStatus.ARRIVED || request.status() == StopStatus.COMPLETED)
                && stop.getActualArrivalTime() == null) {
            stop.setActualArrivalTime(LocalDateTime.now());
        }
        TripStop saved = tripStopRepository.save(stop);
        return toTripStopResponse(saved);
    }

    @Transactional
    public TripPassengerResponse updateTripPassengerStatus(
            Long tripId,
            Long passengerId,
            UpdateTripPassengerStatusRequest request,
            CustomUserDetails currentUser
    ) {
        Trip trip = findTripOrThrow(tripId);
        vehicleService.ensureCanOperateVehicle(trip.getVehicle(), currentUser);

        if (trip.getStatus() != TripStatus.IN_PROGRESS) {
            throw new BadRequestException("Passenger outcomes can only be updated while a trip is IN_PROGRESS.");
        }

        TripPassenger tp = tripPassengerRepository
                .findByTrip_TripIdAndPassenger_PassengerId(tripId, passengerId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip passenger not found."));

        tp.setTravelStatus(request.travelStatus());
        if (request.travelStatus() == PassengerTripStatus.PICKED_UP && tp.getPickupTime() == null) {
            tp.setPickupTime(LocalDateTime.now());
        }
        if (request.travelStatus() == PassengerTripStatus.DROPPED_OFF && tp.getDropoffTime() == null) {
            tp.setDropoffTime(LocalDateTime.now());
        }
        TripPassenger saved = tripPassengerRepository.save(tp);
        return toTripPassengerResponse(saved);
    }

    private ValidatedPlan validateAndEstimatePlan(Vehicle vehicle, ConfirmTripRequest request) {
        List<ConfirmTripStopRequest> orderedStops = request.stops().stream()
                .sorted(Comparator.comparing(ConfirmTripStopRequest::sequenceNumber))
                .toList();

        Set<Integer> sequences = new HashSet<>();
        Map<Long, PassengerProfile> uniquePassengers = new LinkedHashMap<>();
        Map<Long, School> schoolCache = new HashMap<>();
        List<EstimateStopInput> estimateInputs = new ArrayList<>();

        for (ConfirmTripStopRequest stop : orderedStops) {
            if (!sequences.add(stop.sequenceNumber())) {
                throw new BadRequestException("Duplicate stop sequence number: " + stop.sequenceNumber());
            }

            BigDecimal lat = stop.latitude();
            BigDecimal lon = stop.longitude();
            String label = stop.stopType().name();

            if (stop.passengerId() != null) {
                PassengerProfile passenger = passengerProfileRepository.findById(stop.passengerId())
                        .orElseThrow(() -> new ResourceNotFoundException("Passenger not found: " + stop.passengerId()));

                boolean assigned = vehiclePassengerRepository
                        .findByVehicle_VehicleIdAndPassenger_PassengerIdAndStatus(
                                vehicle.getVehicleId(), passenger.getPassengerId(), AssignmentStatus.ACTIVE)
                        .isPresent();
                if (!assigned) {
                    throw new BadRequestException("Passenger #" + passenger.getPassengerId() + " is not actively assigned to this vehicle.");
                }
                uniquePassengers.put(passenger.getPassengerId(), passenger);
                if (lat == null) lat = passenger.getPickupLatitude();
                if (lon == null) lon = passenger.getPickupLongitude();
                label = passenger.getUser().getFirstName() + " " + passenger.getUser().getLastName();
            }

            if (stop.schoolId() != null) {
                School school = schoolCache.computeIfAbsent(stop.schoolId(), id ->
                        schoolRepository.findById(id)
                                .orElseThrow(() -> new ResourceNotFoundException("School not found: " + id)));
                boolean servesSchool = vehicleSchoolRepository
                        .existsByVehicle_VehicleIdAndSchool_SchoolIdAndActiveTrue(vehicle.getVehicleId(), school.getSchoolId());
                if (!servesSchool) {
                    throw new BadRequestException("Vehicle does not serve school: " + school.getName());
                }
                if (lat == null) lat = school.getLatitude();
                if (lon == null) lon = school.getLongitude();
                label = school.getName();
            }

            estimateInputs.add(new EstimateStopInput(
                    stop.sequenceNumber(), stop.stopType(), stop.passengerId(), stop.schoolId(), label, lat, lon));
        }

        if (uniquePassengers.size() > vehicle.getCapacity()) {
            throw new BadRequestException("Confirmed passenger count (" + uniquePassengers.size()
                    + ") exceeds vehicle capacity (" + vehicle.getCapacity() + ").");
        }

        LocalTime plannedStart = request.plannedStartTime() != null
                ? request.plannedStartTime()
                : (request.tripType() == TripType.MORNING ? LocalTime.of(6, 30) : LocalTime.of(13, 30));

        RouteEstimateResponse estimate = routeService.estimateRoute(
                new RouteEstimateRequest(plannedStart, request.tripDate(), estimateInputs));

        return new ValidatedPlan(orderedStops, uniquePassengers, schoolCache, plannedStart, estimate);
    }

    private void persistStopsAndPassengers(Trip trip, ValidatedPlan validated) {
        List<EstimatedStopLeg> legs = validated.estimate().legs();
        for (int i = 0; i < validated.orderedStops().size(); i++) {
            ConfirmTripStopRequest req = validated.orderedStops().get(i);
            EstimatedStopLeg leg = legs.get(i);

            TripStop stop = new TripStop();
            stop.setTrip(trip);
            stop.setSequenceNumber(req.sequenceNumber());
            stop.setStopType(req.stopType());
            if (req.passengerId() != null) {
                stop.setPassenger(validated.uniquePassengers().get(req.passengerId()));
            }
            if (req.schoolId() != null) {
                stop.setSchool(validated.schoolCache().get(req.schoolId()));
            }
            stop.setLatitude(leg.latitude());
            stop.setLongitude(leg.longitude());
            stop.setEstimatedArrivalTime(leg.estimatedArrivalTime());
            stop.setDistanceFromPrevious(leg.distanceFromPreviousKm());
            stop.setEstimatedDurationFromPreviousMinutes(leg.durationFromPreviousMinutes());
            stop.setStatus(StopStatus.PENDING);
            tripStopRepository.save(stop);
        }

        for (PassengerProfile passenger : validated.uniquePassengers().values()) {
            TripPassenger tp = new TripPassenger();
            tp.setTrip(trip);
            tp.setPassenger(passenger);
            tp.setTravelStatus(PassengerTripStatus.EXPECTED);
            tripPassengerRepository.save(tp);
        }
    }

    private Trip findTripOrThrow(Long tripId) {
        return tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip not found: " + tripId));
    }

    private TripResponse toTripResponse(Trip trip) {
        List<TripStopResponse> stops = tripStopRepository
                .findByTrip_TripIdOrderBySequenceNumberAsc(trip.getTripId()).stream()
                .map(TripService::toTripStopResponse)
                .toList();
        List<TripPassengerResponse> passengers = tripPassengerRepository
                .findByTrip_TripId(trip.getTripId()).stream()
                .map(TripService::toTripPassengerResponse)
                .toList();

        return new TripResponse(
                trip.getTripId(),
                trip.getVehicle().getVehicleId(),
                trip.getVehicle().getRegistrationNumber(),
                trip.getDriver().getUserId(),
                trip.getDriver().getFirstName() + " " + trip.getDriver().getLastName(),
                trip.getTripDate(),
                trip.getTripType(),
                trip.getStatus(),
                trip.getPlannedStartTime(),
                trip.getActualStartTime(),
                trip.getActualEndTime(),
                trip.getEstimatedDistance(),
                trip.getEstimatedDurationMinutes(),
                trip.getActualDistance(),
                trip.getActualDurationMinutes(),
                trip.getEstimatedFuelConsumption(),
                trip.getActualFuelConsumption(),
                trip.getConfirmedAt(),
                stops,
                passengers
        );
    }

    private static TripStopResponse toTripStopResponse(TripStop s) {
        return new TripStopResponse(
                s.getTripStopId(),
                s.getSequenceNumber(),
                s.getStopType(),
                s.getPassenger() != null ? s.getPassenger().getPassengerId() : null,
                s.getPassenger() != null
                        ? s.getPassenger().getUser().getFirstName() + " " + s.getPassenger().getUser().getLastName()
                        : null,
                s.getSchool() != null ? s.getSchool().getSchoolId() : null,
                s.getSchool() != null ? s.getSchool().getName() : null,
                s.getLatitude(),
                s.getLongitude(),
                s.getEstimatedArrivalTime(),
                s.getActualArrivalTime(),
                s.getDistanceFromPrevious(),
                s.getEstimatedDurationFromPreviousMinutes(),
                s.getStatus()
        );
    }

    private static TripPassengerResponse toTripPassengerResponse(TripPassenger tp) {
        PassengerProfile p = tp.getPassenger();
        return new TripPassengerResponse(
                tp.getTripPassengerId(),
                p.getPassengerId(),
                p.getUser().getFirstName() + " " + p.getUser().getLastName(),
                p.getSchool().getName(),
                tp.getTravelStatus(),
                tp.getPickupTime(),
                tp.getDropoffTime()
        );
    }

    private record ValidatedPlan(
            List<ConfirmTripStopRequest> orderedStops,
            Map<Long, PassengerProfile> uniquePassengers,
            Map<Long, School> schoolCache,
            LocalTime plannedStartTime,
            RouteEstimateResponse estimate
    ) {
    }
}
