package com.schoolrun.app.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class PassengerDtos {

    private PassengerDtos() {
    }

    public record PassengerProfileResponse(
            Long passengerId,
            String studentCode,
            Long userId,
            String firstName,
            String lastName,
            Long schoolId,
            String schoolName,
            String grade,
            String pickupAddress,
            BigDecimal pickupLatitude,
            BigDecimal pickupLongitude,
            boolean defaultMorningTravel,
            boolean defaultAfternoonTravel,
            Long assignedVehicleId,
            String assignedVehicleRegistration
    ) {
    }

    public record UpsertPassengerProfileRequest(
            @NotNull Long schoolId,
            @NotBlank @Size(max = 30) String grade,
            @NotBlank String pickupAddress,
            BigDecimal pickupLatitude,
            BigDecimal pickupLongitude,
            Boolean defaultMorningTravel,
            Boolean defaultAfternoonTravel
    ) {
    }

    public record DailyTravelStatusResponse(
            Long travelStatusId,
            Long passengerId,
            LocalDate travelDate,
            boolean morningTravel,
            boolean afternoonTravel,
            boolean isDefault,
            Instant updatedAt,
            boolean lateChangeNotificationSent
    ) {
    }

    public record UpdateDailyTravelStatusRequest(
            @NotNull Boolean morningTravel,
            @NotNull Boolean afternoonTravel
    ) {
    }
}
