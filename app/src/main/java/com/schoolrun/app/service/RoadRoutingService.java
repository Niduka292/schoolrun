package com.schoolrun.app.service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Provides real road-network routing (OSRM) and address-to-GPS geocoding (OpenStreetMap Nominatim).
 * Fails gracefully by returning Optional.empty() so callers can fall back cleanly when offline.
 */
@Service
public class RoadRoutingService {

    private static final Logger log = LoggerFactory.getLogger(RoadRoutingService.class);

    public record LatLng(BigDecimal latitude, BigDecimal longitude) {
    }

    public record RoadLeg(BigDecimal distanceKm, int durationMinutes) {
    }

    public record RoadRouteResult(List<RoadLeg> legs, List<List<BigDecimal>> geometry) {
    }

    private volatile HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String osrmBaseUrl;
    private final String nominatimBaseUrl;
    private final String photonBaseUrl;
    private final boolean enabled;
    private final Map<String, Optional<LatLng>> geocodeCache = new ConcurrentHashMap<>();

    public RoadRoutingService(
            @Value("${schoolrun.routing.osrm-base-url:https://router.project-osrm.org}") String osrmBaseUrl,
            @Value("${schoolrun.routing.nominatim-base-url:https://nominatim.openstreetmap.org}") String nominatimBaseUrl,
            @Value("${schoolrun.routing.enabled:true}") boolean enabled
    ) {
        this.osrmBaseUrl = osrmBaseUrl.replaceAll("/+$", "");
        this.nominatimBaseUrl = nominatimBaseUrl.replaceAll("/+$", "");
        this.photonBaseUrl = "https://photon.komoot.io";
        this.enabled = enabled;
        this.objectMapper = new ObjectMapper();
    }

    private HttpClient client() {
        HttpClient c = httpClient;
        if (c == null) {
            synchronized (this) {
                c = httpClient;
                if (c == null) {
                    c = HttpClient.newBuilder()
                            .connectTimeout(Duration.ofSeconds(4))
                            .build();
                    httpClient = c;
                }
            }
        }
        return c;
    }

    /**
     * Computes actual road-network driving legs between ordered waypoints via OSRM,
     * requesting alternatives and selecting the SHORTEST road-distance route along with its road geometry.
     */
    public Optional<RoadRouteResult> getShortestRoadRoute(List<LatLng> waypoints) {
        if (!enabled || waypoints == null || waypoints.size() < 2) {
            return Optional.empty();
        }
        try {
            String coordPath = waypoints.stream()
                    .map(w -> w.longitude().stripTrailingZeros().toPlainString()
                            + "," + w.latitude().stripTrailingZeros().toPlainString())
                    .collect(Collectors.joining(";"));

            URI uri = URI.create(osrmBaseUrl + "/route/v1/driving/" + coordPath
                    + "?alternatives=true&overview=full&geometries=geojson&steps=false");

            HttpRequest req = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(6))
                    .header("User-Agent", "SchoolRun/1.0")
                    .header("Accept", "application/json")
                    .GET()
                    .build();

            HttpResponse<String> resp = client().send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) {
                log.warn("OSRM returned HTTP {} for route request", resp.statusCode());
                return Optional.empty();
            }

            JsonNode root = objectMapper.readTree(resp.body());
            if (!"Ok".equalsIgnoreCase(root.path("code").asText())) {
                log.warn("OSRM returned code={}", root.path("code").asText());
                return Optional.empty();
            }

            JsonNode routes = root.path("routes");
            if (!routes.isArray() || routes.isEmpty()) {
                return Optional.empty();
            }

            // Pick the route with the shortest total road distance among all alternatives
            JsonNode shortestRoute = routes.get(0);
            double minDistance = shortestRoute.path("distance").asDouble(Double.MAX_VALUE);
            for (int r = 1; r < routes.size(); r++) {
                JsonNode candidate = routes.get(r);
                double dist = candidate.path("distance").asDouble(Double.MAX_VALUE);
                if (dist < minDistance) {
                    minDistance = dist;
                    shortestRoute = candidate;
                }
            }

            JsonNode legsNode = shortestRoute.path("legs");
            if (!legsNode.isArray() || legsNode.size() != waypoints.size() - 1) {
                return Optional.empty();
            }

            List<RoadLeg> legs = new ArrayList<>(legsNode.size());
            for (JsonNode leg : legsNode) {
                double meters = leg.path("distance").asDouble(0.0);
                double seconds = leg.path("duration").asDouble(0.0);
                BigDecimal km = BigDecimal.valueOf(meters / 1000.0).setScale(2, RoundingMode.HALF_UP);
                int mins = (int) Math.max(1, Math.round(seconds / 60.0));
                legs.add(new RoadLeg(km, mins));
            }

            // Extract GeoJSON [lon, lat] coordinates and convert to [lat, lon] for map rendering
            List<List<BigDecimal>> geometry = new ArrayList<>();
            JsonNode coordsNode = shortestRoute.path("geometry").path("coordinates");
            if (coordsNode.isArray()) {
                for (JsonNode pt : coordsNode) {
                    if (pt.isArray() && pt.size() >= 2) {
                        BigDecimal lon = BigDecimal.valueOf(pt.get(0).asDouble()).setScale(6, RoundingMode.HALF_UP);
                        BigDecimal lat = BigDecimal.valueOf(pt.get(1).asDouble()).setScale(6, RoundingMode.HALF_UP);
                        geometry.add(List.of(lat, lon));
                    }
                }
            }

            return Optional.of(new RoadRouteResult(legs, geometry));
        } catch (Exception ex) {
            log.warn("OSRM road routing unavailable, falling back to approximate estimate: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Convenience wrapper returning just the road legs for the shortest route.
     */
    public Optional<List<RoadLeg>> getRoadLegs(List<LatLng> waypoints) {
        return getShortestRoadRoute(waypoints).map(RoadRouteResult::legs);
    }

    /**
     * Geocodes a free-text address into GPS coordinates (cached in-memory).
     * Strips Google Plus Codes, tries fuzzy OSM Photon search + Nominatim, and progressively broadens
     * the address (removing house numbers or specific lane prefixes) if an exact match is not in OSM.
     */
    public Optional<LatLng> geocodeAddress(String rawAddress) {
        if (!enabled || rawAddress == null || rawAddress.isBlank()) {
            return Optional.empty();
        }
        String normalizedKey = rawAddress.trim().toLowerCase();
        return geocodeCache.computeIfAbsent(normalizedKey, key -> resolveWithFallbacks(rawAddress.trim()));
    }

    private Optional<LatLng> resolveWithFallbacks(String rawAddress) {
        List<String> candidates = buildGeocodeCandidates(rawAddress);
        for (String candidate : candidates) {
            Optional<LatLng> viaPhoton = fetchPhotonGeocode(candidate);
            if (viaPhoton.isPresent()) {
                return viaPhoton;
            }
            Optional<LatLng> viaNominatim = fetchNominatimGeocode(candidate);
            if (viaNominatim.isPresent()) {
                return viaNominatim;
            }
        }
        log.warn("Unable to geocode address '{}' after {} candidate attempts", rawAddress, candidates.size());
        return Optional.empty();
    }

    static List<String> buildGeocodeCandidates(String rawAddress) {
        // Strip Google Plus Codes like "RWP5+C5G" or "RWQC+QP2"
        String cleaned = rawAddress
                .replaceAll("(?i)\\b[23456789CFGHJMPQRVWX]{4,8}\\+[23456789CFGHJMPQRVWX]{2,3}\\b,?\\s*", "")
                .replaceAll("\\s+", " ")
                .replaceAll("^,\\s*|,$", "")
                .trim();

        java.util.LinkedHashSet<String> candidates = new java.util.LinkedHashSet<>();
        if (!cleaned.isBlank()) {
            candidates.add(cleaned);
            // Strip leading house/building number (e.g. "120 Ahalape Rd, Boralesgamuwa" -> "Ahalape Rd, Boralesgamuwa")
            String noHouseNum = cleaned.replaceFirst("^(?i)(no\\.?\\s*)?\\d+[a-zA-Z/-]*\\s*,?\\s+", "").trim();
            if (!noHouseNum.isBlank()) {
                candidates.add(noHouseNum);
            }
            // Progressively drop leading comma-separated parts (e.g. lane -> road -> town)
            String[] parts = cleaned.split(",");
            for (int i = 1; i < parts.length; i++) {
                String tail = String.join(", ", java.util.Arrays.copyOfRange(parts, i, parts.length)).trim();
                if (!tail.isBlank()) {
                    candidates.add(tail);
                    // Also try without trailing 5-digit postal code
                    String noZip = tail.replaceAll("\\b\\d{5}\\b", "").trim();
                    if (!noZip.isBlank()) {
                        candidates.add(noZip);
                    }
                }
            }
        }
        return new ArrayList<>(candidates);
    }

    private Optional<LatLng> fetchPhotonGeocode(String address) {
        try {
            String encoded = URLEncoder.encode(address, StandardCharsets.UTF_8);
            URI uri = URI.create(photonBaseUrl + "/api/?limit=1&q=" + encoded);

            HttpRequest req = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(4))
                    .header("User-Agent", "SchoolRun/1.0 (school-transport-app)")
                    .header("Accept", "application/json")
                    .GET()
                    .build();

            HttpResponse<String> resp = client().send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) {
                return Optional.empty();
            }

            JsonNode features = objectMapper.readTree(resp.body()).path("features");
            if (!features.isArray() || features.isEmpty()) {
                return Optional.empty();
            }

            JsonNode coords = features.get(0).path("geometry").path("coordinates");
            if (!coords.isArray() || coords.size() < 2) {
                return Optional.empty();
            }
            // GeoJSON coordinates are [lon, lat]
            BigDecimal lon = BigDecimal.valueOf(coords.get(0).asDouble()).setScale(7, RoundingMode.HALF_UP);
            BigDecimal lat = BigDecimal.valueOf(coords.get(1).asDouble()).setScale(7, RoundingMode.HALF_UP);
            return Optional.of(new LatLng(lat, lon));
        } catch (Exception ex) {
            log.debug("Photon geocoding failed for '{}': {}", address, ex.getMessage());
            return Optional.empty();
        }
    }

    private Optional<LatLng> fetchNominatimGeocode(String address) {
        try {
            String encoded = URLEncoder.encode(address, StandardCharsets.UTF_8);
            URI uri = URI.create(nominatimBaseUrl + "/search?format=json&limit=1&q=" + encoded);

            HttpRequest req = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(5))
                    .header("User-Agent", "SchoolRun/1.0 (school-transport-app)")
                    .header("Accept", "application/json")
                    .GET()
                    .build();

            HttpResponse<String> resp = client().send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) {
                log.warn("Nominatim returned HTTP {} for '{}'", resp.statusCode(), address);
                return Optional.empty();
            }

            JsonNode arr = objectMapper.readTree(resp.body());
            if (!arr.isArray() || arr.isEmpty()) {
                return Optional.empty();
            }

            JsonNode first = arr.get(0);
            BigDecimal lat = new BigDecimal(first.path("lat").asText()).setScale(7, RoundingMode.HALF_UP);
            BigDecimal lon = new BigDecimal(first.path("lon").asText()).setScale(7, RoundingMode.HALF_UP);
            return Optional.of(new LatLng(lat, lon));
        } catch (Exception ex) {
            log.warn("Nominatim geocoding failed for '{}': {}", address, ex.getMessage());
            return Optional.empty();
        }
    }
}
