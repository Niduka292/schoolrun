package com.schoolrun.app.dto;

import com.schoolrun.app.enums.PassengerTripStatus;
import com.schoolrun.app.enums.StopStatus;
import com.schoolrun.app.enums.StopType;
import com.schoolrun.app.enums.TripStatus;
import com.schoolrun.app.enums.TripType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public final class TripDtos {

    private TripDtos() {
    }

    public record ConfirmTripStopRequest(
            @NotNull @PositiveOrZero Integer sequenceNumber,
            @NotNull StopType stopType,
            Long passengerId,
            Long schoolId,
            BigDecimal latitude,
            BigDecimal longitude
    ) {
    }

    public record ConfirmTripRequest(
            @NotNull LocalDate tripDate,
            @NotNull TripType tripType,
            LocalTime plannedStartTime,
            @Valid @NotEmpty List<ConfirmTripStopRequest> stops
    ) {
    }

    public record CompleteTripRequest(
            BigDecimal actualDistance,
            BigDecimal actualFuelConsumption
    ) {
    }

    public record UpdateTripStopStatusRequest(
            @NotNull StopStatus status
    ) {
    }

    public record UpdateTripPassengerStatusRequest(
            @NotNull PassengerTripStatus travelStatus
    ) {
    }

    public record TripStopResponse(
            Long tripStopId,
            Integer sequenceNumber,
            StopType stopType,
            Long passengerId,
            String passengerName,
            Long schoolId,
            String schoolName,
            BigDecimal latitude,
            BigDecimal longitude,
            LocalDateTime estimatedArrivalTime,
            LocalDateTime actualArrivalTime,
            BigDecimal distanceFromPrevious,
            Integer estimatedDurationFromPreviousMinutes,
            StopStatus status
    ) {
    }

    public record TripPassengerResponse(
            Long tripPassengerId,
            Long passengerId,
            String passengerName,
            String schoolName,
            PassengerTripStatus travelStatus,
            LocalDateTime pickupTime,
            LocalDateTime dropoffTime
    ) {
    }

    public record TripResponse(
            Long tripId,
            Long vehicleId,
            String vehicleRegistration,
            Long driverId,
            String driverName,
            LocalDate tripDate,
            TripType tripType,
            TripStatus status,
            LocalTime plannedStartTime,
            LocalDateTime actualStartTime,
            LocalDateTime actualEndTime,
            BigDecimal estimatedDistance,
            Integer estimatedDurationMinutes,
            BigDecimal actualDistance,
            Integer actualDurationMinutes,
            BigDecimal estimatedFuelConsumption,
            BigDecimal actualFuelConsumption,
            LocalDateTime confirmedAt,
            List<TripStopResponse> stops,
            List<TripPassengerResponse> passengers
    ) {
    }
}
