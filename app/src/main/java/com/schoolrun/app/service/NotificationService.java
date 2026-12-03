package com.schoolrun.app.service;

import com.schoolrun.app.dto.NotificationDtos.DriverNotificationResponse;
import com.schoolrun.app.enums.TripType;
import com.schoolrun.app.exception.ForbiddenException;
import com.schoolrun.app.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-app notification service for late travel-status changes affecting confirmed trips (FR-036, FR-090, FR-091).
 * Kept schema-free so existing database tables remain untouched.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final Map<String, DriverNotificationResponse> notifications = new ConcurrentHashMap<>();

    public void notifyDriverLateStatusChange(
            Long driverId,
            Long vehicleId,
            Long tripId,
            Long passengerId,
            LocalDate travelDate,
            TripType tripType,
            boolean willTravel
    ) {
        try {
            String id = UUID.randomUUID().toString();
            String statusText = willTravel ? "WILL travel" : "will NOT travel";
            // FR-093: avoid exposing sensitive child details in notification previews
            String message = String.format(
                    "Late travel-status update for %s %s trip (#%d): Passenger #%d updated status to %s. Confirmed trip was NOT automatically modified — please review.",
                    travelDate, tripType, tripId, passengerId, statusText
            );
            DriverNotificationResponse notification = new DriverNotificationResponse(
                    id,
                    driverId,
                    vehicleId,
                    tripId,
                    passengerId,
                    travelDate,
                    tripType,
                    message,
                    false,
                    Instant.now()
            );
            notifications.put(id, notification);
            log.info("AUDIT_NOTIFICATION created notificationId={} driverId={} tripId={} passengerId={} date={} tripType={}",
                    id, driverId, tripId, passengerId, travelDate, tripType);
        } catch (Exception ex) {
            // FR-091: Notification delivery failures must not silently undo a saved travel status change
            log.error("Failed to create driver notification for tripId={} passengerId={}", tripId, passengerId, ex);
        }
    }

    public List<DriverNotificationResponse> getNotificationsForDriver(Long driverId) {
        return notifications.values().stream()
                .filter(n -> n.driverId().equals(driverId))
                .sorted(Comparator.comparing(DriverNotificationResponse::createdAt).reversed())
                .toList();
    }

    public DriverNotificationResponse markAsReviewed(String notificationId, Long driverId) {
        DriverNotificationResponse existing = notifications.get(notificationId);
        if (existing == null) {
            throw new ResourceNotFoundException("Notification not found: " + notificationId);
        }
        if (!existing.driverId().equals(driverId)) {
            throw new ForbiddenException("You are not authorized to review this notification.");
        }
        DriverNotificationResponse updated = new DriverNotificationResponse(
                existing.notificationId(),
                existing.driverId(),
                existing.vehicleId(),
                existing.tripId(),
                existing.passengerId(),
                existing.travelDate(),
                existing.tripType(),
                existing.message(),
                true,
                existing.createdAt()
        );
        notifications.put(notificationId, updated);
        return updated;
    }
}
