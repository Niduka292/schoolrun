package com.schoolrun.app.service;

import com.schoolrun.app.dto.RouteDtos.*;
import com.schoolrun.app.dto.TripDtos.*;
import com.schoolrun.app.enums.*;
import com.schoolrun.app.exception.BadRequestException;
import com.schoolrun.app.model.*;
import com.schoolrun.app.repository.*;
import com.schoolrun.app.security.CustomUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TripServiceTest {

    @Mock private TripRepository tripRepository;
    @Mock private TripStopRepository tripStopRepository;
    @Mock private TripPassengerRepository tripPassengerRepository;
    @Mock private VehicleService vehicleService;
    @Mock private RouteService routeService;
    @Mock private UserRepository userRepository;
    @Mock private PassengerProfileRepository passengerProfileRepository;
    @Mock private SchoolRepository schoolRepository;
    @Mock private VehiclePassengerRepository vehiclePassengerRepository;
    @Mock private VehicleSchoolRepository vehicleSchoolRepository;

    private TripService tripService;

    @BeforeEach
    void setUp() {
        tripService = new TripService(
                tripRepository, tripStopRepository, tripPassengerRepository,
                vehicleService, routeService, userRepository,
                passengerProfileRepository, schoolRepository,
                vehiclePassengerRepository, vehicleSchoolRepository
        );
    }

    @Test
    void confirmTripCreatesTripStopSnapshotAndTripPassengers() {
        User driver = new User();
        driver.setUserId(7L);
        driver.setFirstName("Sunil");
        driver.setLastName("Fernando");

        Vehicle vehicle = new Vehicle();
        vehicle.setVehicleId(10L);
        vehicle.setOwner(driver);
        vehicle.setRegistrationNumber("WP CAA-4455");
        vehicle.setCapacity(10);
        vehicle.setStatus(VehicleStatus.ACTIVE);
        vehicle.setBaselineFuelEfficiency(new BigDecimal("10.0"));

        User childUser = new User();
        childUser.setUserId(20L);
        childUser.setFirstName("Amaya");
        childUser.setLastName("Perera");

        School school = new School();
        school.setSchoolId(1L);
        school.setName("Musaeus College");

        PassengerProfile passenger = new PassengerProfile();
        passenger.setPassengerId(30L);
        passenger.setUser(childUser);
        passenger.setSchool(school);

        VehiclePassenger vp = new VehiclePassenger();
        vp.setVehicle(vehicle);
        vp.setPassenger(passenger);
        vp.setStatus(AssignmentStatus.ACTIVE);

        CustomUserDetails driverPrincipal = new CustomUserDetails(7L, "driver@schoolrun.lk", Set.of(Role.DRIVER));
        LocalDate date = LocalDate.of(2026, 12, 3);

        when(vehicleService.findVehicleOrThrow(10L)).thenReturn(vehicle);
        when(tripRepository.findByVehicle_VehicleIdAndTripDateAndTripType(10L, date, TripType.MORNING)).thenReturn(List.of());
        when(userRepository.findById(7L)).thenReturn(Optional.of(driver));
        when(passengerProfileRepository.findById(30L)).thenReturn(Optional.of(passenger));
        when(vehiclePassengerRepository.findByVehicle_VehicleIdAndPassenger_PassengerIdAndStatus(10L, 30L, AssignmentStatus.ACTIVE))
                .thenReturn(Optional.of(vp));
        when(schoolRepository.findById(1L)).thenReturn(Optional.of(school));
        when(vehicleSchoolRepository.existsByVehicle_VehicleIdAndSchool_SchoolIdAndActiveTrue(10L, 1L)).thenReturn(true);
        when(routeService.estimateRoute(any(RouteEstimateRequest.class))).thenReturn(
                new RouteEstimateResponse(
                        new BigDecimal("12.50"), 35, "Estimate",
                        List.of(
                                new EstimatedStopLeg(0, StopType.PASSENGER_PICKUP, 30L, null, "Amaya", null, null, BigDecimal.ZERO, 0, LocalDateTime.of(date, LocalTime.of(6, 30))),
                                new EstimatedStopLeg(1, StopType.SCHOOL_DROPOFF, null, 1L, "Musaeus", null, null, new BigDecimal("12.50"), 35, LocalDateTime.of(date, LocalTime.of(7, 5)))
                        ),
                        List.of()
                )
        );
        when(tripRepository.save(any(Trip.class))).thenAnswer(inv -> {
            Trip t = inv.getArgument(0);
            t.setTripId(900L);
            return t;
        });
        when(tripStopRepository.findByTrip_TripIdOrderBySequenceNumberAsc(900L)).thenReturn(List.of());
        when(tripPassengerRepository.findByTrip_TripId(900L)).thenReturn(List.of());

        ConfirmTripRequest req = new ConfirmTripRequest(
                date, TripType.MORNING, LocalTime.of(6, 30),
                List.of(
                        new ConfirmTripStopRequest(0, StopType.PASSENGER_PICKUP, 30L, null, null, null),
                        new ConfirmTripStopRequest(1, StopType.SCHOOL_DROPOFF, null, 1L, null, null)
                )
        );

        TripResponse response = tripService.confirmTrip(10L, req, driverPrincipal);

        assertThat(response.tripId()).isEqualTo(900L);
        assertThat(response.status()).isEqualTo(TripStatus.CONFIRMED);
        assertThat(response.confirmedAt()).isNotNull();
        assertThat(response.estimatedDistance()).isEqualByComparingTo("12.50");
        verify(tripPassengerRepository).save(any(TripPassenger.class));
    }

    @Test
    void lifecycleEnforcesValidTransitionsAndPreventsRestartingCompletedTrip() {
        User driver = new User();
        driver.setUserId(7L);
        driver.setFirstName("Sunil");
        driver.setLastName("Fernando");
        Vehicle vehicle = new Vehicle();
        vehicle.setVehicleId(10L);
        vehicle.setRegistrationNumber("WP CAA-4455");

        Trip trip = new Trip();
        trip.setTripId(900L);
        trip.setVehicle(vehicle);
        trip.setDriver(driver);
        trip.setTripDate(LocalDate.of(2026, 12, 3));
        trip.setTripType(TripType.MORNING);
        trip.setStatus(TripStatus.COMPLETED);

        when(tripRepository.findById(900L)).thenReturn(Optional.of(trip));
        CustomUserDetails driverPrincipal = new CustomUserDetails(7L, "driver@schoolrun.lk", Set.of(Role.DRIVER));

        assertThatThrownBy(() -> tripService.startTrip(900L, driverPrincipal))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> tripService.cancelTrip(900L, driverPrincipal))
                .isInstanceOf(BadRequestException.class);
    }
}
