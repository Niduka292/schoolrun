package com.schoolrun.app.service;

import com.schoolrun.app.dto.PassengerDtos.*;
import com.schoolrun.app.enums.AssignmentStatus;
import com.schoolrun.app.enums.TripStatus;
import com.schoolrun.app.enums.TripType;
import com.schoolrun.app.exception.BadRequestException;
import com.schoolrun.app.exception.ResourceNotFoundException;
import com.schoolrun.app.model.*;
import com.schoolrun.app.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
public class PassengerService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int MAX_CODE_ATTEMPTS = 20;

    private final PassengerProfileRepository passengerProfileRepository;
    private final UserRepository userRepository;
    private final SchoolRepository schoolRepository;
    private final VehiclePassengerRepository vehiclePassengerRepository;
    private final DailyTravelStatusRepository dailyTravelStatusRepository;
    private final TripRepository tripRepository;
    private final NotificationService notificationService;
    private final RoadRoutingService roadRoutingService;

    @Autowired
    public PassengerService(
            PassengerProfileRepository passengerProfileRepository,
            UserRepository userRepository,
            SchoolRepository schoolRepository,
            VehiclePassengerRepository vehiclePassengerRepository,
            DailyTravelStatusRepository dailyTravelStatusRepository,
            TripRepository tripRepository,
            NotificationService notificationService,
            RoadRoutingService roadRoutingService
    ) {
        this.passengerProfileRepository = passengerProfileRepository;
        this.userRepository = userRepository;
        this.schoolRepository = schoolRepository;
        this.vehiclePassengerRepository = vehiclePassengerRepository;
        this.dailyTravelStatusRepository = dailyTravelStatusRepository;
        this.tripRepository = tripRepository;
        this.notificationService = notificationService;
        this.roadRoutingService = roadRoutingService;
    }

    public PassengerService(
            PassengerProfileRepository passengerProfileRepository,
            UserRepository userRepository,
            SchoolRepository schoolRepository,
            VehiclePassengerRepository vehiclePassengerRepository,
            DailyTravelStatusRepository dailyTravelStatusRepository,
            TripRepository tripRepository,
            NotificationService notificationService
    ) {
        this(passengerProfileRepository, userRepository, schoolRepository,
                vehiclePassengerRepository, dailyTravelStatusRepository,
                tripRepository, notificationService,
                new RoadRoutingService("https://router.project-osrm.org", "https://nominatim.openstreetmap.org", false));
    }

    @Transactional(readOnly = true)
    public PassengerProfileResponse getMyProfile(Long userId) {
        PassengerProfile profile = passengerProfileRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Passenger profile not found for current user."));
        return toProfileResponse(profile);
    }

    @Transactional
    public PassengerProfileResponse upsertMyProfile(Long userId, UpsertPassengerProfileRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        School school = schoolRepository.findById(request.schoolId())
                .orElseThrow(() -> new ResourceNotFoundException("School not found: " + request.schoolId()));

        if (!school.isActive()) {
            throw new BadRequestException("Selected school is not active.");
        }

        PassengerProfile profile = passengerProfileRepository.findByUser_UserId(userId)
                .orElseGet(() -> {
                    PassengerProfile created = new PassengerProfile();
                    created.setUser(user);
                    created.setStudentCode(generateUniqueStudentCode());
                    return created;
                });

        if (profile.getStudentCode() == null || profile.getStudentCode().isBlank()) {
            profile.setStudentCode(generateUniqueStudentCode());
        }

        if (request.studentName() != null) {
            String trimmedStudentName = request.studentName().trim();
            profile.setStudentName(trimmedStudentName.isBlank() ? null : trimmedStudentName);
        }
        profile.setSchool(school);
        profile.setGrade(request.grade().trim());
        profile.setPickupAddress(request.pickupAddress().trim());
        if (request.pickupLatitude() != null && request.pickupLongitude() != null) {
            profile.setPickupLatitude(request.pickupLatitude());
            profile.setPickupLongitude(request.pickupLongitude());
        } else {
            roadRoutingService.geocodeAddress(request.pickupAddress().trim()).ifPresent(coords -> {
                profile.setPickupLatitude(coords.latitude());
                profile.setPickupLongitude(coords.longitude());
            });
        }
        if (request.defaultMorningTravel() != null) {
            profile.setDefaultMorningTravel(request.defaultMorningTravel());
        }
        if (request.defaultAfternoonTravel() != null) {
            profile.setDefaultAfternoonTravel(request.defaultAfternoonTravel());
        }

        PassengerProfile saved = passengerProfileRepository.save(profile);
        return toProfileResponse(saved);
    }

    @Transactional(readOnly = true)
    public DailyTravelStatusResponse getMyTravelStatus(Long userId, LocalDate date) {
        PassengerProfile profile = passengerProfileRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Passenger profile not found for current user."));

        Optional<DailyTravelStatus> existing =
                dailyTravelStatusRepository.findByPassenger_PassengerIdAndTravelDate(profile.getPassengerId(), date);

        if (existing.isPresent()) {
            DailyTravelStatus status = existing.get();
            return new DailyTravelStatusResponse(
                    status.getTravelStatusId(),
                    profile.getPassengerId(),
                    status.getTravelDate(),
                    status.isMorningTravel(),
                    status.isAfternoonTravel(),
                    false,
                    status.getUpdatedAt(),
                    false
            );
        }

        // FR-032: A new status defaults to morning true and afternoon true (or profile defaults)
        return new DailyTravelStatusResponse(
                null,
                profile.getPassengerId(),
                date,
                profile.isDefaultMorningTravel(),
                profile.isDefaultAfternoonTravel(),
                true,
                null,
                false
        );
    }

    @Transactional
    public DailyTravelStatusResponse upsertMyTravelStatus(
            Long userId,
            LocalDate date,
            UpdateDailyTravelStatusRequest request
    ) {
        PassengerProfile profile = passengerProfileRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Passenger profile not found for current user."));

        DailyTravelStatus status = dailyTravelStatusRepository
                .findByPassenger_PassengerIdAndTravelDate(profile.getPassengerId(), date)
                .orElseGet(() -> {
                    DailyTravelStatus created = new DailyTravelStatus();
                    created.setPassenger(profile);
                    created.setTravelDate(date);
                    return created;
                });

        status.setMorningTravel(request.morningTravel());
        status.setAfternoonTravel(request.afternoonTravel());
        DailyTravelStatus saved = dailyTravelStatusRepository.save(status);

        // FR-036, FR-037, FR-090: If a confirmed/in-progress trip already exists for this passenger's vehicle on this date,
        // notify the responsible driver WITHOUT modifying the confirmed trip.
        boolean notificationSent = notifyDriverIfTripAlreadyConfirmed(profile, date, saved);

        return new DailyTravelStatusResponse(
                saved.getTravelStatusId(),
                profile.getPassengerId(),
                saved.getTravelDate(),
                saved.isMorningTravel(),
                saved.isAfternoonTravel(),
                false,
                saved.getUpdatedAt(),
                notificationSent
        );
    }

    private boolean notifyDriverIfTripAlreadyConfirmed(
            PassengerProfile profile,
            LocalDate date,
            DailyTravelStatus savedStatus
    ) {
        Optional<VehiclePassenger> activeAssignment =
                vehiclePassengerRepository.findByPassenger_PassengerIdAndStatus(
                        profile.getPassengerId(), AssignmentStatus.ACTIVE);
        if (activeAssignment.isEmpty()) {
            return false;
        }

        Long vehicleId = activeAssignment.get().getVehicle().getVehicleId();
        List<Trip> trips = tripRepository.findByVehicle_VehicleIdAndTripDate(vehicleId, date);
        boolean sentAny = false;
        for (Trip trip : trips) {
            if (trip.getStatus() == TripStatus.CONFIRMED || trip.getStatus() == TripStatus.IN_PROGRESS) {
                boolean willTravel = trip.getTripType() == TripType.MORNING
                        ? savedStatus.isMorningTravel()
                        : savedStatus.isAfternoonTravel();
                notificationService.notifyDriverLateStatusChange(
                        trip.getDriver().getUserId(),
                        vehicleId,
                        trip.getTripId(),
                        profile.getPassengerId(),
                        date,
                        trip.getTripType(),
                        willTravel
                );
                sentAny = true;
            }
        }
        return sentAny;
    }

    private String generateUniqueStudentCode() {
        for (int attempt = 0; attempt < MAX_CODE_ATTEMPTS; attempt++) {
            int digits = 100000 + RANDOM.nextInt(900000);
            String candidate = "SR-" + digits;
            if (!passengerProfileRepository.existsByStudentCode(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate a unique student code. Please try again.");
    }

    private PassengerProfileResponse toProfileResponse(PassengerProfile profile) {
        Optional<VehiclePassenger> activeAssignment =
                vehiclePassengerRepository.findByPassenger_PassengerIdAndStatus(
                        profile.getPassengerId(), AssignmentStatus.ACTIVE);

        return new PassengerProfileResponse(
                profile.getPassengerId(),
                profile.getStudentCode(),
                profile.getStudentName(),
                profile.getUser().getUserId(),
                profile.getUser().getFirstName(),
                profile.getUser().getLastName(),
                profile.getSchool().getSchoolId(),
                profile.getSchool().getName(),
                profile.getGrade(),
                profile.getPickupAddress(),
                profile.getPickupLatitude(),
                profile.getPickupLongitude(),
                profile.isDefaultMorningTravel(),
                profile.isDefaultAfternoonTravel(),
                activeAssignment.map(vp -> vp.getVehicle().getVehicleId()).orElse(null),
                activeAssignment.map(vp -> vp.getVehicle().getRegistrationNumber()).orElse(null)
        );
    }
}
