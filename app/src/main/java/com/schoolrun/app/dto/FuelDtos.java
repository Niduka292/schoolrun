package com.schoolrun.app.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class FuelDtos {

    private FuelDtos() {
    }

    public record CreateFuelRecordRequest(
            @NotNull LocalDateTime recordedAt,
            @NotNull @Positive BigDecimal fuelAddedLitres,
            @NotNull @PositiveOrZero BigDecimal odometerReading,
            boolean fullTank,
            Boolean odometerReplacementOverride
    ) {
    }

    public record UpdateFuelRecordRequest(
            LocalDateTime recordedAt,
            @Positive BigDecimal fuelAddedLitres,
            @PositiveOrZero BigDecimal odometerReading,
            Boolean fullTank,
            Boolean odometerReplacementOverride
    ) {
    }

    public record FuelRecordResponse(
            Long fuelRecordId,
            Long vehicleId,
            LocalDateTime recordedAt,
            BigDecimal fuelAddedLitres,
            BigDecimal odometerReading,
            boolean fullTank
    ) {
    }

    /**
     * Clearly separates observed values, calculated full-tank-to-full-tank summaries,
     * and vehicle baseline values (FR-075, FR-076, FR-077). No ML predictions.
     */
    public record FuelSummaryResponse(
            Long vehicleId,
            String vehicleRegistration,
            int totalRecords,
            int fullTankIntervalsUsed,
            BigDecimal totalObservedFuelLitres,
            BigDecimal latestOdometerReading,
            BigDecimal totalObservedDistanceKm,
            BigDecimal calculatedKmPerLitre,
            BigDecimal baselineKmPerLitre,
            String calculationBasis,
            String dataLimitationNote
    ) {
    }
}
