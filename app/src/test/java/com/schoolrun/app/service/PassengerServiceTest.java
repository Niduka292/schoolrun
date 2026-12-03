package com.schoolrun.app.service;

import com.schoolrun.app.dto.PassengerDtos.*;
import com.schoolrun.app.enums.AssignmentStatus;
import com.schoolrun.app.enums.TripStatus;
import com.schoolrun.app.enums.TripType;
import com.schoolrun.app.model.*;
import com.schoolrun.app.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PassengerServiceTest {

    @Mock private PassengerProfileRepository passengerProfileRepository;
    @Mock private UserRepository userRepository;
    @Mock private SchoolRepository schoolRepository;
    @Mock private VehiclePassengerRepository vehiclePassengerRepository;
    @Mock private DailyTravelStatusRepository dailyTravelStatusRepository;
    @Mock private TripRepository tripRepository;

    private NotificationService notificationService;
    private PassengerService passengerService;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationService();
        passengerService = new PassengerService(
                passengerProfileRepository, userRepository, schoolRepository,
                vehiclePassengerRepository, dailyTravelStatusRepository,
                tripRepository, notificationService
        );
    }

    @Test
    void getMyTravelStatusDefaultsToMorningTrueAndAfternoonTrue() {
        PassengerProfile profile = new PassengerProfile();
        profile.setPassengerId(20L);
        profile.setDefaultMorningTravel(true);
        profile.setDefaultAfternoonTravel(true);

        LocalDate date = LocalDate.of(2026, 12, 3);
        when(passengerProfileRepository.findByUser_UserId(5L)).thenReturn(Optional.of(profile));
        when(dailyTravelStatusRepository.findByPassenger_PassengerIdAndTravelDate(20L, date)).thenReturn(Optional.empty());

        DailyTravelStatusResponse response = passengerService.getMyTravelStatus(5L, date);

        assertThat(response.morningTravel()).isTrue();
        assertThat(response.afternoonTravel()).isTrue();
        assertThat(response.isDefault()).isTrue();
    }

    @Test
    void lateTravelStatusChangeNotifiesDriverWithoutModifyingConfirmedTrip() {
        PassengerProfile profile = new PassengerProfile();
        profile.setPassengerId(20L);

        Vehicle vehicle = new Vehicle();
        vehicle.setVehicleId(100L);

        VehiclePassenger vp = new VehiclePassenger();
        vp.setVehicle(vehicle);
        vp.setPassenger(profile);
        vp.setStatus(AssignmentStatus.ACTIVE);

        User driver = new User();
        driver.setUserId(77L);

        Trip confirmedTrip = new Trip();
        confirmedTrip.setTripId(500L);
        confirmedTrip.setVehicle(vehicle);
        confirmedTrip.setDriver(driver);
        confirmedTrip.setTripType(TripType.MORNING);
        confirmedTrip.setStatus(TripStatus.CONFIRMED);

        LocalDate date = LocalDate.of(2026, 12, 3);
        when(passengerProfileRepository.findByUser_UserId(5L)).thenReturn(Optional.of(profile));
        when(dailyTravelStatusRepository.findByPassenger_PassengerIdAndTravelDate(20L, date)).thenReturn(Optional.empty());
        when(dailyTravelStatusRepository.save(any(DailyTravelStatus.class))).thenAnswer(inv -> {
            DailyTravelStatus dts = inv.getArgument(0);
            dts.setTravelStatusId(99L);
            return dts;
        });
        when(vehiclePassengerRepository.findByPassenger_PassengerIdAndStatus(20L, AssignmentStatus.ACTIVE))
                .thenReturn(Optional.of(vp));
        when(tripRepository.findByVehicle_VehicleIdAndTripDate(100L, date)).thenReturn(List.of(confirmedTrip));

        DailyTravelStatusResponse response = passengerService.upsertMyTravelStatus(
                5L, date, new UpdateDailyTravelStatusRequest(false, true));

        assertThat(response.morningTravel()).isFalse();
        assertThat(response.afternoonTravel()).isTrue();
        assertThat(response.lateChangeNotificationSent()).isTrue();
        assertThat(notificationService.getNotificationsForDriver(77L)).hasSize(1);
        assertThat(notificationService.getNotificationsForDriver(77L).get(0).tripId()).isEqualTo(500L);
        // Confirmed trip must NEVER be saved/mutated by a passenger's late status update
        verify(tripRepository, never()).save(any(Trip.class));
    }

    @Test
    void upsertMyProfileGeneratesUniqueStudentCodeForNewProfile() {
        User user = new User();
        user.setUserId(5L);
        user.setFirstName("Kasun");
        user.setLastName("Perera");

        School school = new School();
        school.setSchoolId(1L);
        school.setName("Royal College");
        school.setActive(true);

        when(userRepository.findById(5L)).thenReturn(Optional.of(user));
        when(schoolRepository.findById(1L)).thenReturn(Optional.of(school));
        when(passengerProfileRepository.findByUser_UserId(5L)).thenReturn(Optional.empty());
        when(passengerProfileRepository.existsByStudentCode(any(String.class))).thenReturn(false);
        when(passengerProfileRepository.save(any(PassengerProfile.class))).thenAnswer(inv -> {
            PassengerProfile p = inv.getArgument(0);
            p.setPassengerId(42L);
            return p;
        });
        when(vehiclePassengerRepository.findByPassenger_PassengerIdAndStatus(42L, AssignmentStatus.ACTIVE))
                .thenReturn(Optional.empty());

        PassengerProfileResponse response = passengerService.upsertMyProfile(
                5L,
                new UpsertPassengerProfileRequest(1L, "Grade 6", "12 Flower Rd", null, null, true, true)
        );

        assertThat(response.studentCode()).matches("^SR-\\d{6}$");
    }
}
