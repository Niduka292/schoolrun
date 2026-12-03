package com.schoolrun.app.controller;

import com.schoolrun.app.dto.VehicleDtos.*;
import com.schoolrun.app.enums.Role;
import com.schoolrun.app.exception.UnauthorizedException;
import com.schoolrun.app.security.CustomUserDetails;
import com.schoolrun.app.service.VehicleService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/vehicles")
public class VehicleController {

    private final VehicleService vehicleService;

    public VehicleController(VehicleService vehicleService) {
        this.vehicleService = vehicleService;
    }

    /**
     * When schoolId is provided: public discovery endpoint returning discovery-safe paginated DTOs.
     * When schoolId is omitted: authenticated owner/driver/admin endpoint returning authorized vehicles.
     */
    @GetMapping
    public ResponseEntity<?> listOrDiscoverVehicles(
            @RequestParam(value = "schoolId", required = false) Long schoolId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        if (schoolId != null) {
            return ResponseEntity.ok(vehicleService.discoverVehiclesBySchool(schoolId, page, size));
        }
        if (currentUser == null) {
            throw new UnauthorizedException("Authentication is required to list managed vehicles.");
        }
        return ResponseEntity.ok(vehicleService.getAuthorizedVehicles(currentUser));
    }

    /**
     * Returns public discovery-safe DTO for unauthenticated/passenger callers,
     * or full vehicle detail for authorized owners/drivers/admins.
     */
    @GetMapping("/{vehicleId}")
    public ResponseEntity<?> getVehicle(
            @PathVariable Long vehicleId,
            @RequestParam(value = "publicOnly", defaultValue = "false") boolean publicOnly,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        if (publicOnly || currentUser == null
                || (!currentUser.hasRole(Role.VAN_OWNER)
                && !currentUser.hasRole(Role.DRIVER)
                && !currentUser.hasRole(Role.ADMIN))) {
            return ResponseEntity.ok(vehicleService.getPublicVehicleById(vehicleId));
        }
        return ResponseEntity.ok(vehicleService.getVehicleDetail(vehicleId, currentUser));
    }

    @PostMapping
    public ResponseEntity<VehicleResponse> createVehicle(
            @Valid @RequestBody CreateVehicleRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(vehicleService.createVehicle(request, currentUser));
    }

    @PatchMapping("/{vehicleId}")
    public ResponseEntity<VehicleResponse> updateVehicle(
            @PathVariable Long vehicleId,
            @Valid @RequestBody UpdateVehicleRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(vehicleService.updateVehicle(vehicleId, request, currentUser));
    }

    @PatchMapping("/{vehicleId}/start-location")
    public ResponseEntity<VehicleResponse> updateStartLocation(
            @PathVariable Long vehicleId,
            @Valid @RequestBody UpdateStartLocationRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(vehicleService.updateStartLocation(vehicleId, request, currentUser));
    }

    @GetMapping("/{vehicleId}/schools")
    public ResponseEntity<List<VehicleSchoolResponse>> getVehicleSchools(
            @PathVariable Long vehicleId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(vehicleService.getVehicleSchools(vehicleId, currentUser));
    }

    @PostMapping("/{vehicleId}/schools")
    public ResponseEntity<VehicleSchoolResponse> addSchoolToVehicle(
            @PathVariable Long vehicleId,
            @Valid @RequestBody AssignSchoolRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(vehicleService.addSchoolToVehicle(vehicleId, request, currentUser));
    }

    @DeleteMapping("/{vehicleId}/schools/{schoolId}")
    public ResponseEntity<Void> removeSchoolFromVehicle(
            @PathVariable Long vehicleId,
            @PathVariable Long schoolId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        vehicleService.removeSchoolFromVehicle(vehicleId, schoolId, currentUser);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{vehicleId}/passengers")
    public ResponseEntity<List<VehiclePassengerResponse>> getVehiclePassengers(
            @PathVariable Long vehicleId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(vehicleService.getVehiclePassengers(vehicleId, currentUser));
    }

    @PostMapping("/{vehicleId}/passengers")
    public ResponseEntity<VehiclePassengerResponse> assignPassenger(
            @PathVariable Long vehicleId,
            @Valid @RequestBody AssignPassengerRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(vehicleService.assignPassengerToVehicle(vehicleId, request, currentUser));
    }

    @DeleteMapping("/{vehicleId}/passengers/{passengerId}")
    public ResponseEntity<Void> removePassenger(
            @PathVariable Long vehicleId,
            @PathVariable Long passengerId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        vehicleService.deactivatePassengerAssignment(vehicleId, passengerId, currentUser);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{vehicleId}/travel-status")
    public ResponseEntity<List<VehicleDailyTravelStatusResponse>> getVehicleTravelStatuses(
            @PathVariable Long vehicleId,
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(vehicleService.getVehicleTravelStatuses(vehicleId, date, currentUser));
    }
}
