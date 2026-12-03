package com.schoolrun.app.service;

import com.schoolrun.app.dto.FuelDtos.*;
import com.schoolrun.app.enums.Role;
import com.schoolrun.app.exception.BadRequestException;
import com.schoolrun.app.model.FuelRecord;
import com.schoolrun.app.model.Vehicle;
import com.schoolrun.app.repository.FuelRecordRepository;
import com.schoolrun.app.security.CustomUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FuelServiceTest {

    @Mock private FuelRecordRepository fuelRecordRepository;
    @Mock private VehicleService vehicleService;

    private FuelService fuelService;
    private Vehicle vehicle;
    private CustomUserDetails ownerPrincipal;

    @BeforeEach
    void setUp() {
        fuelService = new FuelService(fuelRecordRepository, vehicleService);
        vehicle = new Vehicle();
        vehicle.setVehicleId(10L);
        vehicle.setRegistrationNumber("WP CAA-4455");
        vehicle.setTankCapacity(new BigDecimal("60.00"));
        vehicle.setBaselineFuelEfficiency(new BigDecimal("11.00"));
        ownerPrincipal = new CustomUserDetails(5L, "owner@schoolrun.lk", Set.of(Role.VAN_OWNER));
    }

    @Test
    void createFuelRecordRejectsDecreasingOdometerWithoutOverride() {
        FuelRecord previous = new FuelRecord();
        previous.setFuelRecordId(1L);
        previous.setVehicle(vehicle);
        previous.setRecordedAt(LocalDateTime.of(2026, 12, 1, 8, 0));
        previous.setOdometerReading(new BigDecimal("50000.00"));
        previous.setFuelAddedLitres(new BigDecimal("40.00"));
        previous.setFullTank(true);

        when(vehicleService.findVehicleOrThrow(10L)).thenReturn(vehicle);
        when(fuelRecordRepository.findByVehicle_VehicleIdOrderByRecordedAtAsc(10L)).thenReturn(List.of(previous));

        CreateFuelRecordRequest badReq = new CreateFuelRecordRequest(
                LocalDateTime.of(2026, 12, 2, 8, 0),
                new BigDecimal("35.00"),
                new BigDecimal("49500.00"),
                true,
                false
        );

        assertThatThrownBy(() -> fuelService.createFuelRecord(10L, badReq, ownerPrincipal))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("lower than the previous");
    }

    @Test
    void createFuelRecordRejectsQuantityAboveTankCapacityTolerance() {
        when(vehicleService.findVehicleOrThrow(10L)).thenReturn(vehicle);

        CreateFuelRecordRequest overfill = new CreateFuelRecordRequest(
                LocalDateTime.of(2026, 12, 2, 8, 0),
                new BigDecimal("90.00"),
                new BigDecimal("50200.00"),
                true,
                false
        );

        assertThatThrownBy(() -> fuelService.createFuelRecord(10L, overfill, ownerPrincipal))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("exceeds vehicle tank capacity");
    }

    @Test
    void fuelSummaryComputesFullTankToFullTankEfficiency() {
        FuelRecord r1 = makeRecord(1L, LocalDateTime.of(2026, 11, 1, 8, 0), "45.00", "10000.00", true);
        FuelRecord r2 = makeRecord(2L, LocalDateTime.of(2026, 11, 10, 8, 0), "20.00", "10250.00", false);
        FuelRecord r3 = makeRecord(3L, LocalDateTime.of(2026, 11, 20, 8, 0), "30.00", "10500.00", true);

        when(vehicleService.findVehicleOrThrow(10L)).thenReturn(vehicle);
        when(fuelRecordRepository.findByVehicle_VehicleIdOrderByRecordedAtAsc(10L)).thenReturn(List.of(r1, r2, r3));

        FuelSummaryResponse summary = fuelService.getFuelSummary(10L, ownerPrincipal);

        // Between r1 (10000) and r3 (10500): 500 km / (20 + 30 = 50 L) = 10.00 km/L
        assertThat(summary.fullTankIntervalsUsed()).isEqualTo(1);
        assertThat(summary.calculatedKmPerLitre()).isEqualByComparingTo("10.00");
        assertThat(summary.calculationBasis()).isEqualTo("FULL_TANK_INTERVALS");
        assertThat(summary.baselineKmPerLitre()).isEqualByComparingTo("11.00");
    }

    private FuelRecord makeRecord(Long id, LocalDateTime at, String litres, String odo, boolean full) {
        FuelRecord r = new FuelRecord();
        r.setFuelRecordId(id);
        r.setVehicle(vehicle);
        r.setRecordedAt(at);
        r.setFuelAddedLitres(new BigDecimal(litres));
        r.setOdometerReading(new BigDecimal(odo));
        r.setFullTank(full);
        return r;
    }
}
