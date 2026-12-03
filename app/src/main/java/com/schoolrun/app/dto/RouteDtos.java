package com.schoolrun.app.dto;

import com.schoolrun.app.enums.StopType;
import com.schoolrun.app.enums.TripType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public final class RouteDtos {

    private RouteDtos() {
    }

    public record RouteStopRequest(
            @NotNull @PositiveOrZero Integer sequenceNumber,
            @NotNull StopType stopType,
            Long passengerId,
            Long schoolId,
            BigDecimal latitude,
            BigDecimal longitude
    ) {
    }

    public record RouteStopResponse(
            Long routeStopId,
            Integer sequenceNumber,
            StopType stopType,
            Long passengerId,
            String passengerName,
            Long schoolId,
            String schoolName,
            String label,
            BigDecimal latitude,
            BigDecimal longitude
    ) {
    }

    public record CreateRouteRequest(
            @NotBlank String routeName,
            @NotNull TripType tripType,
            @Valid @NotEmpty List<RouteStopRequest> stops
    ) {
    }

    public record UpdateRouteRequest(
            @NotBlank String routeName,
            @NotNull TripType tripType,
            Boolean active,
            @Valid @NotEmpty List<RouteStopRequest> stops
    ) {
    }

    public record RouteResponse(
            Long routeId,
            Long vehicleId,
            String routeName,
            TripType tripType,
            BigDecimal estimatedDistance,
            Integer estimatedDurationMinutes,
            boolean active,
            List<RouteStopResponse> stops
    ) {
    }

    public record RoutePlanResponse(
            Long vehicleId,
            LocalDate tripDate,
            TripType tripType,
            Long defaultRouteId,
            String defaultRouteName,
            boolean confirmedTripExists,
            Long existingTripId,
            int eligiblePassengerCount,
            BigDecimal estimatedDistanceKm,
            Integer estimatedDurationMinutes,
            List<RouteStopResponse> proposedStops,
            List<String> warnings
    ) {
    }

    public record RouteEstimateRequest(
            LocalTime plannedStartTime,
            LocalDate tripDate,
            @Valid @NotEmpty List<EstimateStopInput> stops
    ) {
    }

    public record EstimateStopInput(
            @NotNull @PositiveOrZero Integer sequenceNumber,
            @NotNull StopType stopType,
            Long passengerId,
            Long schoolId,
            String label,
            BigDecimal latitude,
            BigDecimal longitude
    ) {
    }

    public record EstimatedStopLeg(
            Integer sequenceNumber,
            StopType stopType,
            Long passengerId,
            Long schoolId,
            String label,
            BigDecimal latitude,
            BigDecimal longitude,
            BigDecimal distanceFromPreviousKm,
            Integer durationFromPreviousMinutes,
            LocalDateTime estimatedArrivalTime
    ) {
    }

    public record RouteEstimateResponse(
            BigDecimal totalDistanceKm,
            Integer totalDurationMinutes,
            String disclaimer,
            List<EstimatedStopLeg> legs,
            List<String> warnings,
            List<List<BigDecimal>> routeGeometry
    ) {
        public RouteEstimateResponse(
                BigDecimal totalDistanceKm,
                Integer totalDurationMinutes,
                String disclaimer,
                List<EstimatedStopLeg> legs,
                List<String> warnings
        ) {
            this(totalDistanceKm, totalDurationMinutes, disclaimer, legs, warnings, List.of());
        }
    }
}
