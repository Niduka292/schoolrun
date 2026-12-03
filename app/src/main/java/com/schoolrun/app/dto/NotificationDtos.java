package com.schoolrun.app.dto;

import com.schoolrun.app.enums.TripType;

import java.time.Instant;
import java.time.LocalDate;

public final class NotificationDtos {

    private NotificationDtos() {
    }

    public record DriverNotificationResponse(
            String notificationId,
            Long driverId,
            Long vehicleId,
            Long tripId,
            Long passengerId,
            LocalDate travelDate,
            TripType tripType,
            String message,
            boolean reviewed,
            Instant createdAt
    ) {
    }
}
