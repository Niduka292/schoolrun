package com.schoolrun.app.service;

import com.schoolrun.app.dto.VehicleDtos.*;
import com.schoolrun.app.enums.AssignmentStatus;
import com.schoolrun.app.enums.Role;
import com.schoolrun.app.enums.VehicleStatus;
import com.schoolrun.app.exception.BadRequestException;
import com.schoolrun.app.exception.ConflictException;
import com.schoolrun.app.exception.ForbiddenException;
import com.schoolrun.app.exception.ResourceNotFoundException;
import com.schoolrun.app.model.*;
import com.schoolrun.app.repository.*;
import com.schoolrun.app.security.CustomUserDetails;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class VehicleService {

    private static final Logger log = LoggerFactory.getLogger(VehicleService.class);

    private final VehicleRepository vehicleRepository;
    private final UserRepository userRepository;
    private final SchoolRepository schoolRepository;
    private final VehicleSchoolRepository vehicleSchoolRepository;
    private final VehiclePassengerRepository vehiclePassengerRepository;
    private final PassengerProfileRepository passengerProfileRepository;
    private final DailyTravelStatusRepository dailyTravelStatusRepository;
    private final RoadRoutingService roadRoutingService;

    @Autowired
    public VehicleService(
            VehicleRepository vehicleRepository,
            UserRepository userRepository,
            SchoolRepository schoolRepository,
            VehicleSchoolRepository vehicleSchoolRepository,
            VehiclePassengerRepository vehiclePassengerRepository,
            PassengerProfileRepository passengerProfileRepository,
            DailyTravelStatusRepository dailyTravelStatusRepository,
            RoadRoutingService roadRoutingService
    ) {
        this.vehicleRepository = vehicleRepository;
        this.userRepository = userRepository;
        this.schoolRepository = schoolRepository;
        this.vehicleSchoolRepository = vehicleSchoolRepository;
        this.vehiclePassengerRepository = vehiclePassengerRepository;
        this.passengerProfileRepository = passengerProfileRepository;
        this.dailyTravelStatusRepository = dailyTravelStatusRepository;
        this.roadRoutingService = roadRoutingService;
    }

    public VehicleService(
            VehicleRepository vehicleRepository,
            UserRepository userRepository,
            SchoolRepository schoolRepository,
            VehicleSchoolRepository vehicleSchoolRepository,
            VehiclePassengerRepository vehiclePassengerRepository,
            PassengerProfileRepository passengerProfileRepository,
            DailyTravelStatusRepository dailyTravelStatusRepository
    ) {
        this(vehicleRepository, userRepository, schoolRepository,
                vehicleSchoolRepository, vehiclePassengerRepository,
                passengerProfileRepository, dailyTravelStatusRepository,
                new RoadRoutingService("https://router.project-osrm.org", "https://nominatim.openstreetmap.org", false));
    }

    @Transactional(readOnly = true)
    public PagedVehicleDiscoveryResponse discoverVehiclesBySchool(Long schoolId, int page, int size) {
        if (!schoolRepository.existsById(schoolId)) {
            throw new ResourceNotFoundException("School not found: " + schoolId);
        }
        int safePage = Math.max(0, page);
        int safeSize = Math.min(50, Math.max(1, size));

        List<VehiclePublicResponse> allActive = vehicleSchoolRepository
                .findBySchool_SchoolIdAndActiveTrue(schoolId).stream()
                .map(VehicleSchool::getVehicle)
                .filter(v -> v.getStatus() == VehicleStatus.ACTIVE)
                .distinct()
                .map(this::toPublicResponse)
                .toList();

        int fromIndex = Math.min(safePage * safeSize, allActive.size());
        int toIndex = Math.min(fromIndex + safeSize, allActive.size());
        List<VehiclePublicResponse> slice = allActive.subList(fromIndex, toIndex);
        int totalPages = (int) Math.ceil((double) allActive.size() / safeSize);

        return new PagedVehicleDiscoveryResponse(slice, safePage, safeSize, allActive.size(), totalPages);
    }

    @Transactional(readOnly = true)
    public VehiclePublicResponse getPublicVehicleById(Long vehicleId) {
        Vehicle vehicle = findVehicleOrThrow(vehicleId);
        if (vehicle.getStatus() != VehicleStatus.ACTIVE) {
            throw new ResourceNotFoundException("Active vehicle not found: " + vehicleId);
        }
        return toPublicResponse(vehicle);
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> getAuthorizedVehicles(CustomUserDetails currentUser) {
        List<Vehicle> vehicles;
        if (currentUser.hasRole(Role.ADMIN)) {
            vehicles = vehicleRepository.findAll();
        } else if (currentUser.hasRole(Role.VAN_OWNER)) {
            vehicles = vehicleRepository.findByOwner_UserId(currentUser.getUserId());
        } else if (currentUser.hasRole(Role.DRIVER)) {
            // Drivers can view active vehicles they may operate
            vehicles = vehicleRepository.findByStatus(VehicleStatus.ACTIVE);
        } else {
            throw new ForbiddenException("Only van owners, drivers, or administrators can list managed vehicles.");
        }
        return vehicles.stream().map(this::toVehicleResponse).toList();
    }

    @Transactional(readOnly = true)
    public VehicleResponse getVehicleDetail(Long vehicleId, CustomUserDetails currentUser) {
        Vehicle vehicle = findVehicleOrThrow(vehicleId);
        ensureCanOperateVehicle(vehicle, currentUser);
        return toVehicleResponse(vehicle);
    }

    @Transactional
    public VehicleResponse createVehicle(CreateVehicleRequest request, CustomUserDetails currentUser) {
        if (!currentUser.hasRole(Role.VAN_OWNER) && !currentUser.hasRole(Role.ADMIN)) {
            throw new ForbiddenException("Only van owners or administrators can register vehicles.");
        }

        String normalizedReg = normalizeRegistrationNumber(request.registrationNumber());
        if (vehicleRepository.existsByRegistrationNumber(normalizedReg)) {
            throw new ConflictException("A vehicle with registration number '" + normalizedReg + "' already exists.");
        }

        User owner = userRepository.findById(currentUser.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Owner account not found."));

        Vehicle vehicle = new Vehicle();
        vehicle.setOwner(owner);
        vehicle.setRegistrationNumber(normalizedReg);
        vehicle.setVehicleType(request.vehicleType().trim());
        vehicle.setMake(request.make() != null ? request.make().trim() : null);
        vehicle.setModel(request.model() != null ? request.model().trim() : null);
        vehicle.setYear(request.year());
        vehicle.setCapacity(request.capacity());
        vehicle.setFuelType(request.fuelType());
        vehicle.setTankCapacity(request.tankCapacity());
        vehicle.setBaselineFuelEfficiency(request.baselineFuelEfficiency());
        vehicle.setStatus(VehicleStatus.ACTIVE);
        applyStartLocation(vehicle, request.startAddress(), request.startLatitude(), request.startLongitude());

        Vehicle saved = vehicleRepository.save(vehicle);
        log.info("AUDIT_VEHICLE created vehicleId={} ownerId={} reg={}", saved.getVehicleId(), owner.getUserId(), normalizedReg);
        return toVehicleResponse(saved);
    }

    @Transactional
    public VehicleResponse updateVehicle(Long vehicleId, UpdateVehicleRequest request, CustomUserDetails currentUser) {
        Vehicle vehicle = findVehicleOrThrow(vehicleId);
        ensureOwnerOrAdmin(vehicle, currentUser);

        if (request.vehicleType() != null && !request.vehicleType().isBlank()) {
            vehicle.setVehicleType(request.vehicleType().trim());
        }
        if (request.make() != null) {
            vehicle.setMake(request.make().trim());
        }
        if (request.model() != null) {
            vehicle.setModel(request.model().trim());
        }
        if (request.year() != null) {
            vehicle.setYear(request.year());
        }
        if (request.capacity() != null) {
            long activeCount = vehiclePassengerRepository.countByVehicle_VehicleIdAndStatus(vehicleId, AssignmentStatus.ACTIVE);
            if (request.capacity() < activeCount) {
                throw new BadRequestException("Capacity cannot be less than the current active passenger count (" + activeCount + ").");
            }
            vehicle.setCapacity(request.capacity());
        }
        if (request.fuelType() != null) {
            vehicle.setFuelType(request.fuelType());
        }
        if (request.tankCapacity() != null) {
            vehicle.setTankCapacity(request.tankCapacity());
        }
        if (request.baselineFuelEfficiency() != null) {
            vehicle.setBaselineFuelEfficiency(request.baselineFuelEfficiency());
        }
        if (request.status() != null) {
            vehicle.setStatus(request.status());
        }
        if (request.startAddress() != null || request.startLatitude() != null || request.startLongitude() != null) {
            applyStartLocation(vehicle, request.startAddress(), request.startLatitude(), request.startLongitude());
        }

        Vehicle saved = vehicleRepository.save(vehicle);
        return toVehicleResponse(saved);
    }

    @Transactional
    public VehicleResponse updateStartLocation(
            Long vehicleId,
            UpdateStartLocationRequest request,
            CustomUserDetails currentUser
    ) {
        Vehicle vehicle = findVehicleOrThrow(vehicleId);
        ensureCanOperateVehicle(vehicle, currentUser);

        String addr = request.startAddress() != null ? request.startAddress().trim() : null;
        if ((addr == null || addr.isBlank())
                && request.startLatitude() == null
                && request.startLongitude() == null) {
            // Allow clearing the saved starting point
            vehicle.setStartAddress(null);
            vehicle.setStartLatitude(null);
            vehicle.setStartLongitude(null);
        } else {
            applyStartLocation(vehicle, addr, request.startLatitude(), request.startLongitude());
        }

        Vehicle saved = vehicleRepository.save(vehicle);
        return toVehicleResponse(saved);
    }

    private void applyStartLocation(Vehicle vehicle, String rawAddress, BigDecimal lat, BigDecimal lng) {
        String cleanedAddress = (rawAddress != null && !rawAddress.isBlank()) ? rawAddress.trim() : null;
        if (cleanedAddress != null) {
            vehicle.setStartAddress(cleanedAddress);
        }
        if (lat != null && lng != null) {
            vehicle.setStartLatitude(lat);
            vehicle.setStartLongitude(lng);
        } else if (cleanedAddress != null) {
            roadRoutingService.geocodeAddress(cleanedAddress).ifPresent(coords -> {
                vehicle.setStartLatitude(coords.latitude());
                vehicle.setStartLongitude(coords.longitude());
            });
        }
    }

    @Transactional(readOnly = true)
    public List<VehicleSchoolResponse> getVehicleSchools(Long vehicleId, CustomUserDetails currentUser) {
        Vehicle vehicle = findVehicleOrThrow(vehicleId);
        ensureCanOperateVehicle(vehicle, currentUser);
        return vehicleSchoolRepository.findByVehicle_VehicleId(vehicleId).stream()
                .map(VehicleService::toVehicleSchoolResponse)
                .toList();
    }

    @Transactional
    public VehicleSchoolResponse addSchoolToVehicle(Long vehicleId, AssignSchoolRequest request, CustomUserDetails currentUser) {
        Vehicle vehicle = findVehicleOrThrow(vehicleId);
        ensureOwnerOrAdmin(vehicle, currentUser);

        School school = schoolRepository.findById(request.schoolId())
                .orElseThrow(() -> new ResourceNotFoundException("School not found: " + request.schoolId()));
        if (!school.isActive()) {
            throw new BadRequestException("Cannot associate an inactive school.");
        }

        Optional<VehicleSchool> existing =
                vehicleSchoolRepository.findByVehicle_VehicleIdAndSchool_SchoolId(vehicleId, request.schoolId());
        if (existing.isPresent()) {
            VehicleSchool vs = existing.get();
            if (vs.isActive()) {
                throw new ConflictException("This vehicle already serves the selected school.");
            }
            vs.setActive(true);
            return toVehicleSchoolResponse(vehicleSchoolRepository.save(vs));
        }

        VehicleSchool vs = new VehicleSchool();
        vs.setVehicle(vehicle);
        vs.setSchool(school);
        vs.setActive(true);
        return toVehicleSchoolResponse(vehicleSchoolRepository.save(vs));
    }

    @Transactional
    public void removeSchoolFromVehicle(Long vehicleId, Long schoolId, CustomUserDetails currentUser) {
        Vehicle vehicle = findVehicleOrThrow(vehicleId);
        ensureOwnerOrAdmin(vehicle, currentUser);

        VehicleSchool vs = vehicleSchoolRepository.findByVehicle_VehicleIdAndSchool_SchoolId(vehicleId, schoolId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle-school association not found."));
        vs.setActive(false);
        vehicleSchoolRepository.save(vs);
    }

    @Transactional(readOnly = true)
    public List<VehiclePassengerResponse> getVehiclePassengers(Long vehicleId, CustomUserDetails currentUser) {
        Vehicle vehicle = findVehicleOrThrow(vehicleId);
        ensureCanOperateVehicle(vehicle, currentUser);
        return vehiclePassengerRepository.findByVehicle_VehicleIdAndStatus(vehicleId, AssignmentStatus.ACTIVE).stream()
                .map(VehicleService::toVehiclePassengerResponse)
                .toList();
    }

    @Transactional
    public VehiclePassengerResponse assignPassengerToVehicle(
            Long vehicleId,
            AssignPassengerRequest request,
            CustomUserDetails currentUser
    ) {
        Vehicle vehicle = findVehicleOrThrow(vehicleId);
        ensureCanOperateVehicle(vehicle, currentUser);

        if (vehicle.getStatus() != VehicleStatus.ACTIVE) {
            throw new BadRequestException("Cannot assign passengers to a non-active vehicle.");
        }

        PassengerProfile passenger = resolvePassengerForAssignment(request);

        // FR-025: Passenger can only be assigned to a vehicle that serves their school
        boolean servesSchool = vehicleSchoolRepository.existsByVehicle_VehicleIdAndSchool_SchoolIdAndActiveTrue(
                vehicleId, passenger.getSchool().getSchoolId());
        if (!servesSchool) {
            throw new BadRequestException("This vehicle does not serve the passenger's school (" + passenger.getSchool().getName() + ").");
        }

        // FR-028: Enforce one active vehicle assignment per passenger
        Optional<VehiclePassenger> existingActive =
                vehiclePassengerRepository.findByPassenger_PassengerIdAndStatus(passenger.getPassengerId(), AssignmentStatus.ACTIVE);
        if (existingActive.isPresent()) {
            throw new ConflictException("Passenger already has an active vehicle assignment.");
        }

        // FR-026: Capacity limit validation
        long activeCount = vehiclePassengerRepository.countByVehicle_VehicleIdAndStatus(vehicleId, AssignmentStatus.ACTIVE);
        if (activeCount >= vehicle.getCapacity()) {
            throw new BadRequestException("Vehicle has reached its maximum seating capacity (" + vehicle.getCapacity() + ").");
        }

        VehiclePassenger vp = new VehiclePassenger();
        vp.setVehicle(vehicle);
        vp.setPassenger(passenger);
        vp.setStatus(AssignmentStatus.ACTIVE);
        vp.setJoinedDate(request.joinedDate() != null ? request.joinedDate() : LocalDate.now());
        vp.setLeftDate(null);

        VehiclePassenger saved = vehiclePassengerRepository.save(vp);
        return toVehiclePassengerResponse(saved);
    }

    @Transactional
    public void deactivatePassengerAssignment(Long vehicleId, Long passengerId, CustomUserDetails currentUser) {
        Vehicle vehicle = findVehicleOrThrow(vehicleId);
        ensureOwnerOrAdmin(vehicle, currentUser);

        VehiclePassenger vp = vehiclePassengerRepository
                .findByVehicle_VehicleIdAndPassenger_PassengerIdAndStatus(vehicleId, passengerId, AssignmentStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Active passenger assignment not found."));

        // FR-027: Deactivate instead of delete to preserve trip history
        vp.setStatus(AssignmentStatus.INACTIVE);
        vp.setLeftDate(LocalDate.now());
        vehiclePassengerRepository.save(vp);
    }

    @Transactional(readOnly = true)
    public List<VehicleDailyTravelStatusResponse> getVehicleTravelStatuses(
            Long vehicleId,
            LocalDate date,
            CustomUserDetails currentUser
    ) {
        Vehicle vehicle = findVehicleOrThrow(vehicleId);
        ensureCanOperateVehicle(vehicle, currentUser);

        List<VehiclePassenger> activeAssignments =
                vehiclePassengerRepository.findByVehicle_VehicleIdAndStatus(vehicleId, AssignmentStatus.ACTIVE);
        if (activeAssignments.isEmpty()) {
            return List.of();
        }

        List<Long> passengerIds = activeAssignments.stream()
                .map(vp -> vp.getPassenger().getPassengerId())
                .toList();

        Map<Long, DailyTravelStatus> statusByPassengerId = dailyTravelStatusRepository
                .findByPassenger_PassengerIdInAndTravelDate(passengerIds, date).stream()
                .collect(Collectors.toMap(
                        dts -> dts.getPassenger().getPassengerId(),
                        Function.identity(),
                        (a, b) -> a
                ));

        return activeAssignments.stream().map(vp -> {
            PassengerProfile p = vp.getPassenger();
            DailyTravelStatus saved = statusByPassengerId.get(p.getPassengerId());
            boolean morning = saved != null ? saved.isMorningTravel() : p.isDefaultMorningTravel();
            boolean afternoon = saved != null ? saved.isAfternoonTravel() : p.isDefaultAfternoonTravel();
            return new VehicleDailyTravelStatusResponse(
                    p.getPassengerId(),
                    p.getUser().getFirstName() + " " + p.getUser().getLastName(),
                    p.getGrade(),
                    p.getSchool().getSchoolId(),
                    p.getSchool().getName(),
                    p.getPickupAddress(),
                    p.getPickupLatitude(),
                    p.getPickupLongitude(),
                    date,
                    morning,
                    afternoon,
                    saved == null
            );
        }).toList();
    }

    public Vehicle findVehicleOrThrow(Long vehicleId) {
        return vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found: " + vehicleId));
    }

    public void ensureOwnerOrAdmin(Vehicle vehicle, CustomUserDetails currentUser) {
        boolean isOwner = vehicle.getOwner().getUserId().equals(currentUser.getUserId());
        if (!isOwner && !currentUser.hasRole(Role.ADMIN)) {
            throw new ForbiddenException("Only the vehicle owner or an administrator can perform this action.");
        }
    }

    public void ensureCanOperateVehicle(Vehicle vehicle, CustomUserDetails currentUser) {
        boolean isOwner = vehicle.getOwner().getUserId().equals(currentUser.getUserId());
        boolean isDriverOrAdmin = currentUser.hasRole(Role.DRIVER) || currentUser.hasRole(Role.ADMIN);
        if (!isOwner && !isDriverOrAdmin) {
            throw new ForbiddenException("You do not have permission to access operational details for this vehicle.");
        }
    }

    public static String normalizeRegistrationNumber(String raw) {
        return raw.trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private VehiclePublicResponse toPublicResponse(Vehicle vehicle) {
        int activeCount = (int) vehiclePassengerRepository.countByVehicle_VehicleIdAndStatus(
                vehicle.getVehicleId(), AssignmentStatus.ACTIVE);
        int availableSeats = Math.max(0, vehicle.getCapacity() - activeCount);

        List<SchoolSummary> schools = vehicleSchoolRepository
                .findByVehicle_VehicleIdAndActiveTrue(vehicle.getVehicleId()).stream()
                .map(vs -> new SchoolSummary(
                        vs.getSchool().getSchoolId(),
                        vs.getSchool().getName(),
                        vs.getSchool().getAddress()
                ))
                .toList();

        User owner = vehicle.getOwner();
        return new VehiclePublicResponse(
                vehicle.getVehicleId(),
                vehicle.getRegistrationNumber(),
                vehicle.getVehicleType(),
                vehicle.getMake(),
                vehicle.getModel(),
                vehicle.getYear(),
                vehicle.getCapacity(),
                activeCount,
                availableSeats,
                vehicle.getStatus(),
                owner.getFirstName() + " " + owner.getLastName(),
                owner.getPhoneNumber(),
                schools
        );
    }

    private VehicleResponse toVehicleResponse(Vehicle vehicle) {
        int activeCount = (int) vehiclePassengerRepository.countByVehicle_VehicleIdAndStatus(
                vehicle.getVehicleId(), AssignmentStatus.ACTIVE);
        int availableSeats = Math.max(0, vehicle.getCapacity() - activeCount);

        List<SchoolSummary> schools = vehicleSchoolRepository
                .findByVehicle_VehicleIdAndActiveTrue(vehicle.getVehicleId()).stream()
                .map(vs -> new SchoolSummary(
                        vs.getSchool().getSchoolId(),
                        vs.getSchool().getName(),
                        vs.getSchool().getAddress()
                ))
                .toList();

        User owner = vehicle.getOwner();
        return new VehicleResponse(
                vehicle.getVehicleId(),
                owner.getUserId(),
                owner.getFirstName() + " " + owner.getLastName(),
                owner.getPhoneNumber(),
                vehicle.getRegistrationNumber(),
                vehicle.getVehicleType(),
                vehicle.getMake(),
                vehicle.getModel(),
                vehicle.getYear(),
                vehicle.getCapacity(),
                activeCount,
                availableSeats,
                vehicle.getFuelType(),
                vehicle.getTankCapacity(),
                vehicle.getBaselineFuelEfficiency(),
                vehicle.getStatus(),
                vehicle.getStartAddress(),
                vehicle.getStartLatitude(),
                vehicle.getStartLongitude(),
                schools
        );
    }

    private static VehicleSchoolResponse toVehicleSchoolResponse(VehicleSchool vs) {
        return new VehicleSchoolResponse(
                vs.getVehicleSchoolId(),
                vs.getVehicle().getVehicleId(),
                vs.getSchool().getSchoolId(),
                vs.getSchool().getName(),
                vs.getSchool().getAddress(),
                vs.isActive()
        );
    }

    private PassengerProfile resolvePassengerForAssignment(AssignPassengerRequest request) {
        if (request.studentCode() != null && !request.studentCode().isBlank()) {
            String normalized = normalizeStudentCode(request.studentCode());
            return passengerProfileRepository.findByStudentCode(normalized)
                    .orElseThrow(() -> new ResourceNotFoundException("No student found with code: " + normalized));
        }
        if (request.passengerId() != null) {
            return passengerProfileRepository.findById(request.passengerId())
                    .orElseThrow(() -> new ResourceNotFoundException("Passenger profile not found: " + request.passengerId()));
        }
        throw new BadRequestException("A valid student code is required to assign a student to this vehicle.");
    }

    public static String normalizeStudentCode(String raw) {
        String cleaned = raw.trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", "");
        if (cleaned.matches("^\\d{6}$")) {
            return "SR-" + cleaned;
        }
        if (cleaned.matches("^SR\\d{6}$")) {
            return "SR-" + cleaned.substring(2);
        }
        return cleaned;
    }

    private static VehiclePassengerResponse toVehiclePassengerResponse(VehiclePassenger vp) {
        PassengerProfile p = vp.getPassenger();
        return new VehiclePassengerResponse(
                vp.getVehiclePassengerId(),
                vp.getVehicle().getVehicleId(),
                p.getPassengerId(),
                p.getStudentCode(),
                p.getUser().getFirstName() + " " + p.getUser().getLastName(),
                p.getUser().getPhoneNumber(),
                p.getSchool().getSchoolId(),
                p.getSchool().getName(),
                p.getGrade(),
                p.getPickupAddress(),
                p.getPickupLatitude(),
                p.getPickupLongitude(),
                vp.getStatus(),
                vp.getJoinedDate(),
                vp.getLeftDate()
        );
    }
}
