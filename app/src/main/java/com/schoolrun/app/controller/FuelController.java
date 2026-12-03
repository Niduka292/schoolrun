package com.schoolrun.app.controller;

import com.schoolrun.app.dto.FuelDtos.*;
import com.schoolrun.app.security.CustomUserDetails;
import com.schoolrun.app.service.FuelService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/vehicles/{vehicleId}")
public class FuelController {

    private final FuelService fuelService;

    public FuelController(FuelService fuelService) {
        this.fuelService = fuelService;
    }

    @PostMapping("/fuel-records")
    public ResponseEntity<FuelRecordResponse> createFuelRecord(
            @PathVariable Long vehicleId,
            @Valid @RequestBody CreateFuelRecordRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(fuelService.createFuelRecord(vehicleId, request, currentUser));
    }

    @GetMapping("/fuel-records")
    public ResponseEntity<List<FuelRecordResponse>> getFuelRecords(
            @PathVariable Long vehicleId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(fuelService.getFuelRecords(vehicleId, currentUser));
    }

    @GetMapping("/fuel-records/{fuelRecordId}")
    public ResponseEntity<FuelRecordResponse> getFuelRecordById(
            @PathVariable Long vehicleId,
            @PathVariable Long fuelRecordId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(fuelService.getFuelRecordById(vehicleId, fuelRecordId, currentUser));
    }

    @PatchMapping("/fuel-records/{fuelRecordId}")
    public ResponseEntity<FuelRecordResponse> updateFuelRecord(
            @PathVariable Long vehicleId,
            @PathVariable Long fuelRecordId,
            @Valid @RequestBody UpdateFuelRecordRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(fuelService.updateFuelRecord(vehicleId, fuelRecordId, request, currentUser));
    }

    @GetMapping("/fuel-summary")
    public ResponseEntity<FuelSummaryResponse> getFuelSummary(
            @PathVariable Long vehicleId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(fuelService.getFuelSummary(vehicleId, currentUser));
    }
}
