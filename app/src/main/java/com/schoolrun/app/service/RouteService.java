package com.schoolrun.app.service;

import com.schoolrun.app.dto.RouteDtos.*;
import com.schoolrun.app.enums.AssignmentStatus;
import com.schoolrun.app.enums.StopType;
import com.schoolrun.app.enums.TripStatus;
import com.schoolrun.app.enums.TripType;
import com.schoolrun.app.exception.BadRequestException;
import com.schoolrun.app.exception.ResourceNotFoundException;
import com.schoolrun.app.model.*;
import com.schoolrun.app.repository.*;
import com.schoolrun.app.security.CustomUserDetails;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class RouteService {

    private static final double EARTH_RADIUS_KM = 6371.0;
    private static final double ROAD_DISTANCE_FACTOR = 1.25;
    private static final double AVERAGE_URBAN_SPEED_KMH = 25.0;
    private static final int STOP_DWELL_MINUTES = 2;
    private static final String ESTIMATE_DISCLAIMER =
            "Distances, durations, and arrival times are map-based estimates and not guarantees; traffic and road conditions may vary.";

    private final RouteRepository routeRepository;
    private final RouteStopRepository routeStopRepository;
    private final VehicleService vehicleService;
    private final VehiclePassengerRepository vehiclePassengerRepository;
    private final PassengerProfileRepository passengerProfileRepository;
    private final SchoolRepository schoolRepository;
    private final DailyTravelStatusRepository dailyTravelStatusRepository;
    private final TripRepository tripRepository;
    private final RoadRoutingService roadRoutingService;

    @Autowired
    public RouteService(
            RouteRepository routeRepository,
            RouteStopRepository routeStopRepository,
            VehicleService vehicleService,
            VehiclePassengerRepository vehiclePassengerRepository,
            PassengerProfileRepository passengerProfileRepository,
            SchoolRepository schoolRepository,
            DailyTravelStatusRepository dailyTravelStatusRepository,
            TripRepository tripRepository,
            RoadRoutingService roadRoutingService
    ) {
        this.routeRepository = routeRepository;
        this.routeStopRepository = routeStopRepository;
        this.vehicleService = vehicleService;
        this.vehiclePassengerRepository = vehiclePassengerRepository;
        this.passengerProfileRepository = passengerProfileRepository;
        this.schoolRepository = schoolRepository;
        this.dailyTravelStatusRepository = dailyTravelStatusRepository;
        this.tripRepository = tripRepository;
        this.roadRoutingService = roadRoutingService;
    }

    public RouteService(
            RouteRepository routeRepository,
            RouteStopRepository routeStopRepository,
            VehicleService vehicleService,
            VehiclePassengerRepository vehiclePassengerRepository,
            PassengerProfileRepository passengerProfileRepository,
            SchoolRepository schoolRepository,
            DailyTravelStatusRepository dailyTravelStatusRepository,
            TripRepository tripRepository
    ) {
        this(routeRepository, routeStopRepository, vehicleService,
                vehiclePassengerRepository, passengerProfileRepository,
                schoolRepository, dailyTravelStatusRepository, tripRepository,
                new RoadRoutingService("https://router.project-osrm.org", "https://nominatim.openstreetmap.org", false));
    }

    @Transactional(readOnly = true)
    public List<RouteResponse> getVehicleRoutes(Long vehicleId, CustomUserDetails currentUser) {
        Vehicle vehicle = vehicleService.findVehicleOrThrow(vehicleId);
        vehicleService.ensureCanOperateVehicle(vehicle, currentUser);
        return routeRepository.findByVehicle_VehicleId(vehicleId).stream()
                .map(this::toRouteResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public RouteResponse getRouteById(Long vehicleId, Long routeId, CustomUserDetails currentUser) {
        Vehicle vehicle = vehicleService.findVehicleOrThrow(vehicleId);
        vehicleService.ensureCanOperateVehicle(vehicle, currentUser);
        Route route = findRouteForVehicleOrThrow(vehicleId, routeId);
        return toRouteResponse(route);
    }

    @Transactional
    public RouteResponse createRoute(Long vehicleId, CreateRouteRequest request, CustomUserDetails currentUser) {
        Vehicle vehicle = vehicleService.findVehicleOrThrow(vehicleId);
        vehicleService.ensureOwnerOrAdmin(vehicle, currentUser);
        validateStopSequences(request.stops());

        // Deactivate any previous active default route for the same vehicle & trip type
        routeRepository.findByVehicle_VehicleIdAndTripTypeAndActiveTrue(vehicleId, request.tripType())
                .ifPresent(existing -> {
                    existing.setActive(false);
                    routeRepository.save(existing);
                });

        Route route = new Route();
        route.setVehicle(vehicle);
        route.setRouteName(request.routeName().trim());
        route.setTripType(request.tripType());
        route.setActive(true);

        RouteEstimateResponse estimate = estimateFromRouteStopRequests(request.stops(), null, null);
        route.setEstimatedDistance(estimate.totalDistanceKm());
        route.setEstimatedDurationMinutes(estimate.totalDurationMinutes());

        Route savedRoute = routeRepository.save(route);
        saveRouteStops(savedRoute, request.stops());
        return toRouteResponse(savedRoute);
    }

    @Transactional
    public RouteResponse updateRoute(Long vehicleId, Long routeId, UpdateRouteRequest request, CustomUserDetails currentUser) {
        Vehicle vehicle = vehicleService.findVehicleOrThrow(vehicleId);
        vehicleService.ensureOwnerOrAdmin(vehicle, currentUser);
        Route route = findRouteForVehicleOrThrow(vehicleId, routeId);
        validateStopSequences(request.stops());

        route.setRouteName(request.routeName().trim());
        route.setTripType(request.tripType());
        if (request.active() != null) {
            route.setActive(request.active());
        }

        RouteEstimateResponse estimate = estimateFromRouteStopRequests(request.stops(), null, null);
        route.setEstimatedDistance(estimate.totalDistanceKm());
        route.setEstimatedDurationMinutes(estimate.totalDurationMinutes());

        routeStopRepository.deleteByRoute_RouteId(route.getRouteId());
        routeStopRepository.flush();
        saveRouteStops(route, request.stops());

        Route saved = routeRepository.save(route);
        return toRouteResponse(saved);
    }

    @Transactional
    public void deactivateRoute(Long vehicleId, Long routeId, CustomUserDetails currentUser) {
        Vehicle vehicle = vehicleService.findVehicleOrThrow(vehicleId);
        vehicleService.ensureOwnerOrAdmin(vehicle, currentUser);
        Route route = findRouteForVehicleOrThrow(vehicleId, routeId);
        route.setActive(false);
        routeRepository.save(route);
    }

    /**
     * Generates a working route plan from the saved default route template and eligible passenger travel statuses.
     * Read-only: does NOT persist any route edits or trip records (FR-043, FR-044).
     */
    @Transactional(readOnly = true)
    public RoutePlanResponse buildRoutePlan(
            Long vehicleId,
            LocalDate tripDate,
            TripType tripType,
            CustomUserDetails currentUser
    ) {
        Vehicle vehicle = vehicleService.findVehicleOrThrow(vehicleId);
        vehicleService.ensureCanOperateVehicle(vehicle, currentUser);

        List<String> warnings = new ArrayList<>();

        Optional<Trip> existingTrip = tripRepository
                .findByVehicle_VehicleIdAndTripDateAndTripType(vehicleId, tripDate, tripType).stream()
                .filter(t -> t.getStatus() != TripStatus.CANCELLED)
                .findFirst();

        List<VehiclePassenger> activeAssignments =
                vehiclePassengerRepository.findByVehicle_VehicleIdAndStatus(vehicleId, AssignmentStatus.ACTIVE);
        List<Long> passengerIds = activeAssignments.stream()
                .map(vp -> vp.getPassenger().getPassengerId())
                .toList();

        Map<Long, DailyTravelStatus> statusMap = passengerIds.isEmpty()
                ? Map.of()
                : dailyTravelStatusRepository.findByPassenger_PassengerIdInAndTravelDate(passengerIds, tripDate)
                .stream()
                .collect(Collectors.toMap(
                        dts -> dts.getPassenger().getPassengerId(),
                        Function.identity(),
                        (a, b) -> a
                ));

        List<PassengerProfile> eligiblePassengers = activeAssignments.stream()
                .map(VehiclePassenger::getPassenger)
                .filter(p -> {
                    DailyTravelStatus status = statusMap.get(p.getPassengerId());
                    if (tripType == TripType.MORNING) {
                        return status != null ? status.isMorningTravel() : p.isDefaultMorningTravel();
                    }
                    return status != null ? status.isAfternoonTravel() : p.isDefaultAfternoonTravel();
                })
                .toList();

        Set<Long> eligibleIds = eligiblePassengers.stream()
                .map(PassengerProfile::getPassengerId)
                .collect(Collectors.toSet());

        Optional<Route> defaultRouteOpt =
                routeRepository.findByVehicle_VehicleIdAndTripTypeAndActiveTrue(vehicleId, tripType);

        List<RouteStopResponse> proposedStops = new ArrayList<>();
        Set<Long> includedPassengerIds = new HashSet<>();
        int seq = 0;

        if (defaultRouteOpt.isPresent()) {
            List<RouteStop> templateStops =
                    routeStopRepository.findByRoute_RouteIdOrderBySequenceNumberAsc(defaultRouteOpt.get().getRouteId());
            for (RouteStop stop : templateStops) {
                if (stop.getPassenger() != null) {
                    if (!eligibleIds.contains(stop.getPassenger().getPassengerId())) {
                        continue; // Passenger is not traveling on this trip
                    }
                    includedPassengerIds.add(stop.getPassenger().getPassengerId());
                }
                proposedStops.add(toRouteStopResponse(stop, seq++));
            }
        } else {
            warnings.add("No active default route template exists for " + tripType + ". Generated a stop list from assigned passengers and schools.");
        }

        // Append any eligible passengers missing from the default route template
        Set<Long> includedSchoolIds = proposedStops.stream()
                .map(RouteStopResponse::schoolId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (tripType == TripType.AFTERNOON) {
            // Afternoon: school pickups first, then passenger dropoffs
            for (PassengerProfile p : eligiblePassengers) {
                School s = p.getSchool();
                if (!includedSchoolIds.contains(s.getSchoolId())) {
                    proposedStops.add(new RouteStopResponse(
                            null, seq++, StopType.SCHOOL_PICKUP,
                            null, null, s.getSchoolId(), s.getName(),
                            s.getName(), s.getLatitude(), s.getLongitude()
                    ));
                    includedSchoolIds.add(s.getSchoolId());
                }
            }
        }

        for (PassengerProfile p : eligiblePassengers) {
            if (!includedPassengerIds.contains(p.getPassengerId())) {
                StopType stopType = tripType == TripType.MORNING
                        ? StopType.PASSENGER_PICKUP
                        : StopType.PASSENGER_DROPOFF;
                String name = p.getUser().getFirstName() + " " + p.getUser().getLastName();
                proposedStops.add(new RouteStopResponse(
                        null, seq++, stopType,
                        p.getPassengerId(), name, null, null,
                        name + " (" + p.getPickupAddress() + ")",
                        p.getPickupLatitude(), p.getPickupLongitude()
                ));
                if (defaultRouteOpt.isPresent()) {
                    warnings.add("Passenger " + name + " is traveling today but was not in the default route template; appended to working route.");
                }
            }
        }

        if (tripType == TripType.MORNING) {
            // Morning: ensure every eligible passenger's school is included as a dropoff
            for (PassengerProfile p : eligiblePassengers) {
                School s = p.getSchool();
                if (!includedSchoolIds.contains(s.getSchoolId())) {
                    proposedStops.add(new RouteStopResponse(
                            null, seq++, StopType.SCHOOL_DROPOFF,
                            null, null, s.getSchoolId(), s.getName(),
                            s.getName(), s.getLatitude(), s.getLongitude()
                    ));
                    includedSchoolIds.add(s.getSchoolId());
                }
            }
        }

        // Automatically prepend the vehicle's saved Starting Point (Home / Depot) if no START stop exists
        boolean hasStartStop = proposedStops.stream().anyMatch(s -> s.stopType() == StopType.START);
        boolean hasVehicleStart = hasCoordinates(vehicle.getStartLatitude(), vehicle.getStartLongitude())
                || (vehicle.getStartAddress() != null && !vehicle.getStartAddress().isBlank());
        if (!hasStartStop && hasVehicleStart) {
            String startLabel = (vehicle.getStartAddress() != null && !vehicle.getStartAddress().isBlank())
                    ? "Journey Start (" + vehicle.getStartAddress() + ")"
                    : "Journey Start (Home)";
            List<RouteStopResponse> withStart = new ArrayList<>(proposedStops.size() + 1);
            withStart.add(new RouteStopResponse(
                    null, 0, StopType.START,
                    null, null, null, null,
                    startLabel,
                    vehicle.getStartLatitude(),
                    vehicle.getStartLongitude()
            ));
            int reSeq = 1;
            for (RouteStopResponse existing : proposedStops) {
                withStart.add(new RouteStopResponse(
                        existing.routeStopId(), reSeq++, existing.stopType(),
                        existing.passengerId(), existing.passengerName(),
                        existing.schoolId(), existing.schoolName(),
                        existing.label(), existing.latitude(), existing.longitude()
                ));
            }
            proposedStops = withStart;
        }

        List<EstimateStopInput> estimateInputs = proposedStops.stream()
                .map(s -> new EstimateStopInput(
                        s.sequenceNumber(), s.stopType(), s.passengerId(), s.schoolId(),
                        s.label(), s.latitude(), s.longitude()))
                .toList();

        BigDecimal estDist = BigDecimal.ZERO;
        int estDur = 0;
        if (!estimateInputs.isEmpty()) {
            LocalTime defaultStart = tripType == TripType.MORNING ? LocalTime.of(6, 30) : LocalTime.of(13, 30);
            RouteEstimateResponse est = estimateRoute(new RouteEstimateRequest(defaultStart, tripDate, estimateInputs));
            estDist = est.totalDistanceKm();
            estDur = est.totalDurationMinutes();
            warnings.addAll(est.warnings());
        }

        return new RoutePlanResponse(
                vehicleId,
                tripDate,
                tripType,
                defaultRouteOpt.map(Route::getRouteId).orElse(null),
                defaultRouteOpt.map(Route::getRouteName).orElse(null),
                existingTrip.isPresent(),
                existingTrip.map(Trip::getTripId).orElse(null),
                eligiblePassengers.size(),
                estDist,
                estDur,
                proposedStops,
                warnings
        );
    }

    /**
     * Stateless route estimate (FR-046, FR-047, FR-048). Performs ZERO database writes.
     * Uses real road-network routing (OSRM) with automatic address geocoding for stops missing GPS coordinates,
     * falling back gracefully to Haversine/approximate estimates only if road routing is unavailable.
     */
    @Transactional(readOnly = true)
    public RouteEstimateResponse estimateRoute(RouteEstimateRequest request) {
        List<EstimateStopInput> ordered = request.stops().stream()
                .sorted(Comparator.comparing(EstimateStopInput::sequenceNumber))
                .toList();

        LocalDate baseDate = request.tripDate() != null ? request.tripDate() : LocalDate.now();
        LocalTime startTime = request.plannedStartTime() != null ? request.plannedStartTime() : LocalTime.of(6, 30);
        LocalDateTime currentEta = LocalDateTime.of(baseDate, startTime);

        List<String> warnings = new ArrayList<>();

        // Resolve missing coordinates from DB records or Nominatim address geocoding
        List<EstimateStopInput> resolved = new ArrayList<>(ordered.size());
        boolean allHaveCoords = true;
        for (EstimateStopInput stop : ordered) {
            EstimateStopInput withCoords = resolveStopCoordinates(stop);
            resolved.add(withCoords);
            if (!hasCoordinates(withCoords.latitude(), withCoords.longitude())) {
                allHaveCoords = false;
            }
        }

        // Request shortest multi-stop road route (and polyline geometry) from OSRM
        List<RoadRoutingService.RoadLeg> osrmLegs = null;
        List<List<BigDecimal>> routeGeometry = new ArrayList<>();
        if (allHaveCoords && resolved.size() >= 2) {
            List<RoadRoutingService.LatLng> waypoints = resolved.stream()
                    .map(s -> new RoadRoutingService.LatLng(s.latitude(), s.longitude()))
                    .toList();
            Optional<RoadRoutingService.RoadRouteResult> fullRoute = roadRoutingService.getShortestRoadRoute(waypoints);
            if (fullRoute.isPresent()) {
                osrmLegs = fullRoute.get().legs();
                routeGeometry.addAll(fullRoute.get().geometry());
            } else {
                // Fallback for mocks that stub getRoadLegs directly
                osrmLegs = roadRoutingService.getRoadLegs(waypoints).orElse(null);
            }
            if (osrmLegs == null) {
                warnings.add("Road routing service (OSRM) is temporarily unavailable; using approximate distance estimate.");
            }
        }

        BigDecimal totalDistance = BigDecimal.ZERO;
        int totalDuration = 0;
        List<EstimatedStopLeg> legs = new ArrayList<>();

        EstimateStopInput previous = null;
        for (int i = 0; i < resolved.size(); i++) {
            EstimateStopInput stop = resolved.get(i);
            BigDecimal legDistance = BigDecimal.ZERO;
            int legDuration = 0;

            if (previous != null) {
                if (osrmLegs != null) {
                    RoadRoutingService.RoadLeg roadLeg = osrmLegs.get(i - 1);
                    legDistance = roadLeg.distanceKm();
                    int dwell = (stop.stopType() == StopType.PASSENGER_PICKUP
                            || stop.stopType() == StopType.PASSENGER_DROPOFF)
                            ? STOP_DWELL_MINUTES : 0;
                    legDuration = roadLeg.durationMinutes() + dwell;
                } else if (hasCoordinates(previous.latitude(), previous.longitude())
                        && hasCoordinates(stop.latitude(), stop.longitude())) {
                    List<RoadRoutingService.LatLng> pairPoints = List.of(
                            new RoadRoutingService.LatLng(previous.latitude(), previous.longitude()),
                            new RoadRoutingService.LatLng(stop.latitude(), stop.longitude())
                    );
                    Optional<RoadRoutingService.RoadRouteResult> pairRoute = roadRoutingService.getShortestRoadRoute(pairPoints);
                    if (pairRoute.isPresent() && !pairRoute.get().legs().isEmpty()) {
                        RoadRoutingService.RoadLeg roadLeg = pairRoute.get().legs().get(0);
                        legDistance = roadLeg.distanceKm();
                        int dwell = (stop.stopType() == StopType.PASSENGER_PICKUP
                                || stop.stopType() == StopType.PASSENGER_DROPOFF)
                                ? STOP_DWELL_MINUTES : 0;
                        legDuration = roadLeg.durationMinutes() + dwell;
                        routeGeometry.addAll(pairRoute.get().geometry());
                    } else {
                        double km = haversineKm(
                                previous.latitude().doubleValue(), previous.longitude().doubleValue(),
                                stop.latitude().doubleValue(), stop.longitude().doubleValue()
                        ) * ROAD_DISTANCE_FACTOR;
                        legDistance = BigDecimal.valueOf(km).setScale(2, RoundingMode.HALF_UP);
                        int travelMins = (int) Math.max(1, Math.round((km / AVERAGE_URBAN_SPEED_KMH) * 60.0));
                        legDuration = travelMins + STOP_DWELL_MINUTES;
                    }
                } else {
                    // Fallback leg estimate when coordinates are still missing after geocoding
                    legDistance = BigDecimal.valueOf(1.50).setScale(2, RoundingMode.HALF_UP);
                    legDuration = 5;
                    String name = stop.label() != null ? stop.label() : ("Stop #" + stop.sequenceNumber());
                    warnings.add(name + " is missing GPS coordinates and could not be geocoded; using 1.5 km / 5 min fallback.");
                }
                totalDistance = totalDistance.add(legDistance);
                totalDuration += legDuration;
                currentEta = currentEta.plusMinutes(legDuration);
            }

            // Warn if estimated school arrival is after defaultStartTime (non-blocking per PRD Section 12)
            if (stop.stopType() == StopType.SCHOOL_DROPOFF && stop.schoolId() != null) {
                final LocalDateTime arrivalCheck = currentEta;
                schoolRepository.findById(stop.schoolId()).ifPresent(school -> {
                    if (school.getDefaultStartTime() != null
                            && arrivalCheck.toLocalTime().isAfter(school.getDefaultStartTime())) {
                        warnings.add("Estimated arrival at " + school.getName() + " ("
                                + arrivalCheck.toLocalTime() + ") is after school start time ("
                                + school.getDefaultStartTime() + ").");
                    }
                });
            }

            legs.add(new EstimatedStopLeg(
                    stop.sequenceNumber(),
                    stop.stopType(),
                    stop.passengerId(),
                    stop.schoolId(),
                    stop.label(),
                    stop.latitude(),
                    stop.longitude(),
                    legDistance,
                    legDuration,
                    currentEta
            ));
            previous = stop;
        }

        return new RouteEstimateResponse(
                totalDistance.setScale(2, RoundingMode.HALF_UP),
                totalDuration,
                ESTIMATE_DISCLAIMER,
                legs,
                warnings,
                routeGeometry
        );
    }

    private EstimateStopInput resolveStopCoordinates(EstimateStopInput stop) {
        if (hasCoordinates(stop.latitude(), stop.longitude())) {
            return stop;
        }
        BigDecimal lat = null;
        BigDecimal lng = null;

        if (stop.passengerId() != null) {
            Optional<PassengerProfile> profileOpt = passengerProfileRepository.findById(stop.passengerId());
            if (profileOpt.isPresent()) {
                PassengerProfile p = profileOpt.get();
                if (hasCoordinates(p.getPickupLatitude(), p.getPickupLongitude())) {
                    lat = p.getPickupLatitude();
                    lng = p.getPickupLongitude();
                } else if (p.getPickupAddress() != null && !p.getPickupAddress().isBlank()) {
                    Optional<RoadRoutingService.LatLng> geo = roadRoutingService.geocodeAddress(p.getPickupAddress());
                    if (geo.isPresent()) {
                        lat = geo.get().latitude();
                        lng = geo.get().longitude();
                    }
                }
            }
        } else if (stop.schoolId() != null) {
            Optional<School> schoolOpt = schoolRepository.findById(stop.schoolId());
            if (schoolOpt.isPresent()) {
                School s = schoolOpt.get();
                if (hasCoordinates(s.getLatitude(), s.getLongitude())) {
                    lat = s.getLatitude();
                    lng = s.getLongitude();
                } else {
                    Optional<RoadRoutingService.LatLng> geo = roadRoutingService
                            .geocodeAddress(s.getName() + ", " + s.getAddress())
                            .or(() -> roadRoutingService.geocodeAddress(s.getName()))
                            .or(() -> roadRoutingService.geocodeAddress(s.getAddress()));
                    if (geo.isPresent()) {
                        lat = geo.get().latitude();
                        lng = geo.get().longitude();
                    }
                }
            }
        }

        if (lat != null && lng != null) {
            return new EstimateStopInput(
                    stop.sequenceNumber(), stop.stopType(), stop.passengerId(),
                    stop.schoolId(), stop.label(), lat, lng
            );
        }
        return stop;
    }

    private RouteEstimateResponse estimateFromRouteStopRequests(
            List<RouteStopRequest> stops,
            LocalDate tripDate,
            LocalTime startTime
    ) {
        List<EstimateStopInput> inputs = stops.stream()
                .map(s -> new EstimateStopInput(
                        s.sequenceNumber(), s.stopType(), s.passengerId(), s.schoolId(),
                        null, s.latitude(), s.longitude()))
                .toList();
        return estimateRoute(new RouteEstimateRequest(startTime, tripDate, inputs));
    }

    private void saveRouteStops(Route route, List<RouteStopRequest> stopRequests) {
        List<RouteStopRequest> ordered = stopRequests.stream()
                .sorted(Comparator.comparing(RouteStopRequest::sequenceNumber))
                .toList();

        for (RouteStopRequest req : ordered) {
            RouteStop stop = new RouteStop();
            stop.setRoute(route);
            stop.setSequenceNumber(req.sequenceNumber());
            stop.setStopType(req.stopType());

            if (req.passengerId() != null) {
                PassengerProfile passenger = passengerProfileRepository.findById(req.passengerId())
                        .orElseThrow(() -> new ResourceNotFoundException("Passenger not found: " + req.passengerId()));
                stop.setPassenger(passenger);
                stop.setLatitude(req.latitude() != null ? req.latitude() : passenger.getPickupLatitude());
                stop.setLongitude(req.longitude() != null ? req.longitude() : passenger.getPickupLongitude());
            } else if (req.schoolId() != null) {
                School school = schoolRepository.findById(req.schoolId())
                        .orElseThrow(() -> new ResourceNotFoundException("School not found: " + req.schoolId()));
                stop.setSchool(school);
                stop.setLatitude(req.latitude() != null ? req.latitude() : school.getLatitude());
                stop.setLongitude(req.longitude() != null ? req.longitude() : school.getLongitude());
            } else {
                stop.setLatitude(req.latitude());
                stop.setLongitude(req.longitude());
            }
            routeStopRepository.save(stop);
        }
    }

    private void validateStopSequences(List<RouteStopRequest> stops) {
        Set<Integer> seen = new HashSet<>();
        for (RouteStopRequest stop : stops) {
            if (!seen.add(stop.sequenceNumber())) {
                throw new BadRequestException("Duplicate stop sequence number: " + stop.sequenceNumber());
            }
        }
    }

    private Route findRouteForVehicleOrThrow(Long vehicleId, Long routeId) {
        Route route = routeRepository.findById(routeId)
                .orElseThrow(() -> new ResourceNotFoundException("Route not found: " + routeId));
        if (!route.getVehicle().getVehicleId().equals(vehicleId)) {
            throw new ResourceNotFoundException("Route " + routeId + " does not belong to vehicle " + vehicleId);
        }
        return route;
    }

    private RouteResponse toRouteResponse(Route route) {
        List<RouteStopResponse> stops = routeStopRepository
                .findByRoute_RouteIdOrderBySequenceNumberAsc(route.getRouteId()).stream()
                .map(s -> toRouteStopResponse(s, s.getSequenceNumber()))
                .toList();
        return new RouteResponse(
                route.getRouteId(),
                route.getVehicle().getVehicleId(),
                route.getRouteName(),
                route.getTripType(),
                route.getEstimatedDistance(),
                route.getEstimatedDurationMinutes(),
                route.isActive(),
                stops
        );
    }

    private RouteStopResponse toRouteStopResponse(RouteStop stop, int sequenceNumber) {
        Long passengerId = stop.getPassenger() != null ? stop.getPassenger().getPassengerId() : null;
        String passengerName = stop.getPassenger() != null
                ? stop.getPassenger().getUser().getFirstName() + " " + stop.getPassenger().getUser().getLastName()
                : null;
        Long schoolId = stop.getSchool() != null ? stop.getSchool().getSchoolId() : null;
        String schoolName = stop.getSchool() != null ? stop.getSchool().getName() : null;
        String label = passengerName != null
                ? passengerName + " (" + stop.getPassenger().getPickupAddress() + ")"
                : (schoolName != null ? schoolName : stop.getStopType().name());

        return new RouteStopResponse(
                stop.getRouteStopId(),
                sequenceNumber,
                stop.getStopType(),
                passengerId,
                passengerName,
                schoolId,
                schoolName,
                label,
                stop.getLatitude(),
                stop.getLongitude()
        );
    }

    private static boolean hasCoordinates(BigDecimal lat, BigDecimal lon) {
        return lat != null && lon != null;
    }

    private static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_KM * c;
    }
}
