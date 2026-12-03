package com.schoolrun.app.controller;

import com.schoolrun.app.dto.RouteDtos.*;
import com.schoolrun.app.enums.TripType;
import com.schoolrun.app.security.CustomUserDetails;
import com.schoolrun.app.service.RouteService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class RouteController {

    private final RouteService routeService;

    public RouteController(RouteService routeService) {
        this.routeService = routeService;
    }

    @GetMapping("/vehicles/{vehicleId}/routes")
    public ResponseEntity<List<RouteResponse>> getVehicleRoutes(
            @PathVariable Long vehicleId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(routeService.getVehicleRoutes(vehicleId, currentUser));
    }

    @PostMapping("/vehicles/{vehicleId}/routes")
    public ResponseEntity<RouteResponse> createRoute(
            @PathVariable Long vehicleId,
            @Valid @RequestBody CreateRouteRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(routeService.createRoute(vehicleId, request, currentUser));
    }

    @GetMapping("/vehicles/{vehicleId}/routes/{routeId}")
    public ResponseEntity<RouteResponse> getRouteById(
            @PathVariable Long vehicleId,
            @PathVariable Long routeId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(routeService.getRouteById(vehicleId, routeId, currentUser));
    }

    @PutMapping("/vehicles/{vehicleId}/routes/{routeId}")
    public ResponseEntity<RouteResponse> updateRoute(
            @PathVariable Long vehicleId,
            @PathVariable Long routeId,
            @Valid @RequestBody UpdateRouteRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(routeService.updateRoute(vehicleId, routeId, request, currentUser));
    }

    @DeleteMapping("/vehicles/{vehicleId}/routes/{routeId}")
    public ResponseEntity<Void> deactivateRoute(
            @PathVariable Long vehicleId,
            @PathVariable Long routeId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        routeService.deactivateRoute(vehicleId, routeId, currentUser);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/vehicles/{vehicleId}/route-plan")
    public ResponseEntity<RoutePlanResponse> getRoutePlan(
            @PathVariable Long vehicleId,
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam("tripType") TripType tripType,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(routeService.buildRoutePlan(vehicleId, date, tripType, currentUser));
    }

    /**
     * Stateless route estimate; performs no database writes.
     */
    @PostMapping("/routes/estimate")
    public ResponseEntity<RouteEstimateResponse> estimateRoute(
            @Valid @RequestBody RouteEstimateRequest request
    ) {
        return ResponseEntity.ok(routeService.estimateRoute(request));
    }
}
