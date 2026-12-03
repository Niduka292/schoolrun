package com.schoolrun.app.controller;

import com.schoolrun.app.dto.NotificationDtos.DriverNotificationResponse;
import com.schoolrun.app.security.CustomUserDetails;
import com.schoolrun.app.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ResponseEntity<List<DriverNotificationResponse>> getMyNotifications(
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(notificationService.getNotificationsForDriver(currentUser.getUserId()));
    }

    @PostMapping("/{notificationId}/review")
    public ResponseEntity<DriverNotificationResponse> markAsReviewed(
            @PathVariable String notificationId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(notificationService.markAsReviewed(notificationId, currentUser.getUserId()));
    }
}
