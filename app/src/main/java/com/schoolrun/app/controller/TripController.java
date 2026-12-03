package com.schoolrun.app.controller;

import com.schoolrun.app.dto.TripDtos.*;
import com.schoolrun.app.security.CustomUserDetails;
import com.schoolrun.app.service.TripService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class TripController {

    private final TripService tripService;

    public TripController(TripService tripService) {
        this.tripService = tripService;
    }

    @PostMapping("/vehicles/{vehicleId}/trips")
    public ResponseEntity<TripResponse> confirmTrip(
            @PathVariable Long vehicleId,
            @Valid @RequestBody ConfirmTripRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(tripService.confirmTrip(vehicleId, request, currentUser));
    }

    @GetMapping("/vehicles/{vehicleId}/trips")
    public ResponseEntity<List<TripResponse>> getVehicleTrips(
            @PathVariable Long vehicleId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(tripService.getTripsForVehicle(vehicleId, currentUser));
    }

    @GetMapping("/trips/{tripId}")
    public ResponseEntity<TripResponse> getTripById(
            @PathVariable Long tripId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(tripService.getTripById(tripId, currentUser));
    }

    @PutMapping("/trips/{tripId}")
    public ResponseEntity<TripResponse> adjustConfirmedTrip(
            @PathVariable Long tripId,
            @Valid @RequestBody ConfirmTripRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(tripService.adjustConfirmedTrip(tripId, request, currentUser));
    }

    @PostMapping("/trips/{tripId}/start")
    public ResponseEntity<TripResponse> startTrip(
            @PathVariable Long tripId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(tripService.startTrip(tripId, currentUser));
    }

    @PostMapping("/trips/{tripId}/complete")
    public ResponseEntity<TripResponse> completeTrip(
            @PathVariable Long tripId,
            @RequestBody(required = false) CompleteTripRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(tripService.completeTrip(tripId, request, currentUser));
    }

    @PostMapping("/trips/{tripId}/cancel")
    public ResponseEntity<TripResponse> cancelTrip(
            @PathVariable Long tripId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(tripService.cancelTrip(tripId, currentUser));
    }

    @PatchMapping("/trips/{tripId}/stops/{tripStopId}")
    public ResponseEntity<TripStopResponse> updateStopStatus(
            @PathVariable Long tripId,
            @PathVariable Long tripStopId,
            @Valid @RequestBody UpdateTripStopStatusRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(tripService.updateTripStopStatus(tripId, tripStopId, request, currentUser));
    }

    @PatchMapping("/trips/{tripId}/passengers/{passengerId}")
    public ResponseEntity<TripPassengerResponse> updatePassengerStatus(
            @PathVariable Long tripId,
            @PathVariable Long passengerId,
            @Valid @RequestBody UpdateTripPassengerStatusRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(tripService.updateTripPassengerStatus(tripId, passengerId, request, currentUser));
    }
}
