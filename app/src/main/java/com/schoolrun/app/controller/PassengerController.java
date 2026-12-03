package com.schoolrun.app.controller;

import com.schoolrun.app.dto.PassengerDtos.*;
import com.schoolrun.app.security.CustomUserDetails;
import com.schoolrun.app.service.PassengerService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/passengers/me")
public class PassengerController {

    private final PassengerService passengerService;

    public PassengerController(PassengerService passengerService) {
        this.passengerService = passengerService;
    }

    @GetMapping
    public ResponseEntity<PassengerProfileResponse> getMyProfile(
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(passengerService.getMyProfile(currentUser.getUserId()));
    }

    @PatchMapping
    public ResponseEntity<PassengerProfileResponse> patchMyProfile(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody UpsertPassengerProfileRequest request
    ) {
        return ResponseEntity.ok(passengerService.upsertMyProfile(currentUser.getUserId(), request));
    }

    @PutMapping
    public ResponseEntity<PassengerProfileResponse> putMyProfile(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody UpsertPassengerProfileRequest request
    ) {
        return ResponseEntity.ok(passengerService.upsertMyProfile(currentUser.getUserId(), request));
    }

    @GetMapping("/travel-status")
    public ResponseEntity<DailyTravelStatusResponse> getMyTravelStatus(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(passengerService.getMyTravelStatus(currentUser.getUserId(), date));
    }

    @PutMapping("/travel-status/{date}")
    public ResponseEntity<DailyTravelStatusResponse> upsertMyTravelStatus(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Valid @RequestBody UpdateDailyTravelStatusRequest request
    ) {
        return ResponseEntity.ok(passengerService.upsertMyTravelStatus(currentUser.getUserId(), date, request));
    }
}
