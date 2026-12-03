package com.schoolrun.app.service;

import com.schoolrun.app.dto.VehicleDtos.*;
import com.schoolrun.app.enums.*;
import com.schoolrun.app.exception.BadRequestException;
import com.schoolrun.app.exception.ForbiddenException;
import com.schoolrun.app.model.*;
import com.schoolrun.app.repository.*;
import com.schoolrun.app.security.CustomUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VehicleServiceTest {

    @Mock private VehicleRepository vehicleRepository;
    @Mock private UserRepository userRepository;
    @Mock private SchoolRepository schoolRepository;
    @Mock private VehicleSchoolRepository vehicleSchoolRepository;
    @Mock private VehiclePassengerRepository vehiclePassengerRepository;
    @Mock private PassengerProfileRepository passengerProfileRepository;
    @Mock private DailyTravelStatusRepository dailyTravelStatusRepository;

    private VehicleService vehicleService;

    @BeforeEach
    void setUp() {
        vehicleService = new VehicleService(
                vehicleRepository, userRepository, schoolRepository,
                vehicleSchoolRepository, vehiclePassengerRepository,
                passengerProfileRepository, dailyTravelStatusRepository
        );
    }

    @Test
    void discoverVehiclesBySchoolCalculatesAvailableSeatsAndFiltersInactive() {
        School school = new School();
        school.setSchoolId(1L);
        school.setName("Royal College");
        school.setAddress("Colombo 07");

        User owner = new User();
        owner.setUserId(10L);
        owner.setFirstName("Nimal");
        owner.setLastName("Silva");
        owner.setPhoneNumber("+94771112222");

        Vehicle activeVan = new Vehicle();
        activeVan.setVehicleId(100L);
        activeVan.setOwner(owner);
        activeVan.setRegistrationNumber("WP CAB-1234");
        activeVan.setVehicleType("Van");
        activeVan.setCapacity(12);
        activeVan.setStatus(VehicleStatus.ACTIVE);

        Vehicle inactiveVan = new Vehicle();
        inactiveVan.setVehicleId(101L);
        inactiveVan.setOwner(owner);
        inactiveVan.setRegistrationNumber("WP CAB-9999");
        inactiveVan.setVehicleType("Van");
        inactiveVan.setCapacity(10);
        inactiveVan.setStatus(VehicleStatus.MAINTENANCE);

        VehicleSchool vs1 = new VehicleSchool();
        vs1.setVehicle(activeVan);
        vs1.setSchool(school);
        vs1.setActive(true);

        VehicleSchool vs2 = new VehicleSchool();
        vs2.setVehicle(inactiveVan);
        vs2.setSchool(school);
        vs2.setActive(true);

        when(schoolRepository.existsById(1L)).thenReturn(true);
        when(vehicleSchoolRepository.findBySchool_SchoolIdAndActiveTrue(1L)).thenReturn(List.of(vs1, vs2));
        when(vehiclePassengerRepository.countByVehicle_VehicleIdAndStatus(100L, AssignmentStatus.ACTIVE)).thenReturn(5L);
        when(vehicleSchoolRepository.findByVehicle_VehicleIdAndActiveTrue(100L)).thenReturn(List.of(vs1));

        PagedVehicleDiscoveryResponse result = vehicleService.discoverVehiclesBySchool(1L, 0, 10);

        assertThat(result.content()).hasSize(1);
        assertThat(result.content().get(0).registrationNumber()).isEqualTo("WP CAB-1234");
        assertThat(result.content().get(0).availableSeats()).isEqualTo(7);
        assertThat(result.content().get(0).activePassengers()).isEqualTo(5);
    }

    @Test
    void nonOwnerCannotUpdateVehicle() {
        User owner = new User();
        owner.setUserId(10L);
        Vehicle vehicle = new Vehicle();
        vehicle.setVehicleId(100L);
        vehicle.setOwner(owner);

        when(vehicleRepository.findById(100L)).thenReturn(Optional.of(vehicle));
        CustomUserDetails otherOwner = new CustomUserDetails(99L, "other@schoolrun.lk", Set.of(Role.VAN_OWNER));

        assertThatThrownBy(() -> vehicleService.updateVehicle(
                100L, new UpdateVehicleRequest("Van", null, null, null, null, null, null, null, null), otherOwner
        )).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void assignPassengerRejectsIncompatibleSchoolAndCapacityOverflow() {
        User owner = new User();
        owner.setUserId(10L);
        Vehicle vehicle = new Vehicle();
        vehicle.setVehicleId(100L);
        vehicle.setOwner(owner);
        vehicle.setCapacity(2);
        vehicle.setStatus(VehicleStatus.ACTIVE);

        School school = new School();
        school.setSchoolId(5L);
        school.setName("Ananda College");

        PassengerProfile passenger = new PassengerProfile();
        passenger.setPassengerId(50L);
        passenger.setSchool(school);

        CustomUserDetails ownerPrincipal = new CustomUserDetails(10L, "owner@schoolrun.lk", Set.of(Role.VAN_OWNER));
        when(vehicleRepository.findById(100L)).thenReturn(Optional.of(vehicle));
        when(passengerProfileRepository.findById(50L)).thenReturn(Optional.of(passenger));

        // 1. Incompatible school
        when(vehicleSchoolRepository.existsByVehicle_VehicleIdAndSchool_SchoolIdAndActiveTrue(100L, 5L)).thenReturn(false);
        assertThatThrownBy(() -> vehicleService.assignPassengerToVehicle(
                100L, new AssignPassengerRequest(50L, LocalDate.now()), ownerPrincipal
        )).isInstanceOf(BadRequestException.class).hasMessageContaining("does not serve");

        // 2. Compatible school, but vehicle at capacity
        when(vehicleSchoolRepository.existsByVehicle_VehicleIdAndSchool_SchoolIdAndActiveTrue(100L, 5L)).thenReturn(true);
        when(vehiclePassengerRepository.findByPassenger_PassengerIdAndStatus(50L, AssignmentStatus.ACTIVE)).thenReturn(Optional.empty());
        when(vehiclePassengerRepository.countByVehicle_VehicleIdAndStatus(100L, AssignmentStatus.ACTIVE)).thenReturn(2L);

        assertThatThrownBy(() -> vehicleService.assignPassengerToVehicle(
                100L, new AssignPassengerRequest(50L, LocalDate.now()), ownerPrincipal
        )).isInstanceOf(BadRequestException.class).hasMessageContaining("capacity");
    }

    @Test
    void deactivatePassengerAssignmentPreservesRecordAsInactive() {
        User owner = new User();
        owner.setUserId(10L);
        Vehicle vehicle = new Vehicle();
        vehicle.setVehicleId(100L);
        vehicle.setOwner(owner);

        VehiclePassenger vp = new VehiclePassenger();
        vp.setVehiclePassengerId(1L);
        vp.setVehicle(vehicle);
        vp.setStatus(AssignmentStatus.ACTIVE);

        when(vehicleRepository.findById(100L)).thenReturn(Optional.of(vehicle));
        when(vehiclePassengerRepository.findByVehicle_VehicleIdAndPassenger_PassengerIdAndStatus(100L, 50L, AssignmentStatus.ACTIVE))
                .thenReturn(Optional.of(vp));
        when(vehiclePassengerRepository.save(any(VehiclePassenger.class))).thenAnswer(inv -> inv.getArgument(0));

        CustomUserDetails ownerPrincipal = new CustomUserDetails(10L, "owner@schoolrun.lk", Set.of(Role.VAN_OWNER));
        vehicleService.deactivatePassengerAssignment(100L, 50L, ownerPrincipal);

        assertThat(vp.getStatus()).isEqualTo(AssignmentStatus.INACTIVE);
        assertThat(vp.getLeftDate()).isEqualTo(LocalDate.now());
    }

    @Test
    void driverCanAssignPassengerUsingStudentCode() {
        User owner = new User();
        owner.setUserId(10L);

        Vehicle vehicle = new Vehicle();
        vehicle.setVehicleId(100L);
        vehicle.setOwner(owner);
        vehicle.setCapacity(10);
        vehicle.setStatus(VehicleStatus.ACTIVE);

        School school = new School();
        school.setSchoolId(5L);
        school.setName("Royal College");

        User studentUser = new User();
        studentUser.setUserId(55L);
        studentUser.setFirstName("Amaya");
        studentUser.setLastName("Silva");
        studentUser.setPhoneNumber("+94771234567");

        PassengerProfile passenger = new PassengerProfile();
        passenger.setPassengerId(50L);
        passenger.setStudentCode("SR-482917");
        passenger.setUser(studentUser);
        passenger.setSchool(school);
        passenger.setGrade("Grade 7");
        passenger.setPickupAddress("10 Park St");

        CustomUserDetails driverPrincipal = new CustomUserDetails(20L, "driver@schoolrun.lk", Set.of(Role.DRIVER));
        when(vehicleRepository.findById(100L)).thenReturn(Optional.of(vehicle));
        when(passengerProfileRepository.findByStudentCode("SR-482917")).thenReturn(Optional.of(passenger));
        when(vehicleSchoolRepository.existsByVehicle_VehicleIdAndSchool_SchoolIdAndActiveTrue(100L, 5L)).thenReturn(true);
        when(vehiclePassengerRepository.findByPassenger_PassengerIdAndStatus(50L, AssignmentStatus.ACTIVE)).thenReturn(Optional.empty());
        when(vehiclePassengerRepository.countByVehicle_VehicleIdAndStatus(100L, AssignmentStatus.ACTIVE)).thenReturn(3L);
        when(vehiclePassengerRepository.save(any(VehiclePassenger.class))).thenAnswer(inv -> {
            VehiclePassenger saved = inv.getArgument(0);
            saved.setVehiclePassengerId(77L);
            return saved;
        });

        VehiclePassengerResponse result = vehicleService.assignPassengerToVehicle(
                100L, new AssignPassengerRequest(null, "482917", LocalDate.now()), driverPrincipal
        );

        assertThat(result.studentCode()).isEqualTo("SR-482917");
        assertThat(result.passengerId()).isEqualTo(50L);
        assertThat(result.passengerName()).isEqualTo("Amaya Silva");
    }
}
