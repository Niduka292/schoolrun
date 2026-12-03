package com.schoolrun.app.service;

import com.schoolrun.app.dto.RouteDtos.*;
import com.schoolrun.app.enums.StopType;
import com.schoolrun.app.model.School;
import com.schoolrun.app.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RouteServiceTest {

    @Mock private RouteRepository routeRepository;
    @Mock private RouteStopRepository routeStopRepository;
    @Mock private VehicleService vehicleService;
    @Mock private VehiclePassengerRepository vehiclePassengerRepository;
    @Mock private PassengerProfileRepository passengerProfileRepository;
    @Mock private SchoolRepository schoolRepository;
    @Mock private DailyTravelStatusRepository dailyTravelStatusRepository;
    @Mock private TripRepository tripRepository;

    private RouteService routeService;

    @BeforeEach
    void setUp() {
        routeService = new RouteService(
                routeRepository, routeStopRepository, vehicleService,
                vehiclePassengerRepository, passengerProfileRepository,
                schoolRepository, dailyTravelStatusRepository, tripRepository
        );
    }

    @Test
    void estimateRouteIsStatelessCalculatesDistanceEtaAndWarnsWhenLate() {
        School school = new School();
        school.setSchoolId(1L);
        school.setName("Visakha Vidyalaya");
        school.setDefaultStartTime(LocalTime.of(7, 0));

        when(schoolRepository.findById(1L)).thenReturn(Optional.of(school));

        RouteEstimateRequest req = new RouteEstimateRequest(
                LocalTime.of(6, 55),
                LocalDate.of(2026, 12, 3),
                List.of(
                        new EstimateStopInput(0, StopType.PASSENGER_PICKUP, 10L, null, "Nugegoda",
                                new BigDecimal("6.8649000"), new BigDecimal("79.8997000")),
                        new EstimateStopInput(1, StopType.SCHOOL_DROPOFF, null, 1L, "Visakha Vidyalaya",
                                new BigDecimal("6.8902000"), new BigDecimal("79.8588000"))
                )
        );

        RouteEstimateResponse response = routeService.estimateRoute(req);

        assertThat(response.totalDistanceKm()).isGreaterThan(BigDecimal.ZERO);
        assertThat(response.totalDurationMinutes()).isGreaterThan(0);
        assertThat(response.legs()).hasSize(2);
        assertThat(response.disclaimer()).contains("estimates");
        assertThat(response.warnings()).anyMatch(w -> w.contains("Visakha Vidyalaya"));

        // Stateless guarantee: no writes to route or trip repositories
        verifyNoInteractions(routeRepository, routeStopRepository, tripRepository);
    }

    @Test
    void estimateRouteUsesRoadRoutingLegsWhenAvailable() {
        RoadRoutingService mockRouting = org.mockito.Mockito.mock(RoadRoutingService.class);
        RouteService serviceWithRoadRouting = new RouteService(
                routeRepository, routeStopRepository, vehicleService,
                vehiclePassengerRepository, passengerProfileRepository,
                schoolRepository, dailyTravelStatusRepository, tripRepository,
                mockRouting
        );

        when(mockRouting.getRoadLegs(org.mockito.ArgumentMatchers.anyList())).thenReturn(Optional.of(List.of(
                new RoadRoutingService.RoadLeg(new BigDecimal("4.85"), 11),
                new RoadRoutingService.RoadLeg(new BigDecimal("9.40"), 22)
        )));

        RouteEstimateRequest req = new RouteEstimateRequest(
                LocalTime.of(6, 30),
                LocalDate.of(2026, 12, 3),
                List.of(
                        new EstimateStopInput(1, StopType.START, null, null, "Home",
                                new BigDecimal("6.8397"), new BigDecimal("79.9121")),
                        new EstimateStopInput(2, StopType.PASSENGER_PICKUP, 10L, null, "Niduka",
                                new BigDecimal("6.8482"), new BigDecimal("79.9001")),
                        new EstimateStopInput(3, StopType.SCHOOL_DROPOFF, null, 1L, "Visakha Vidyalaya",
                                new BigDecimal("6.8902"), new BigDecimal("79.8588"))
                )
        );

        RouteEstimateResponse response = serviceWithRoadRouting.estimateRoute(req);

        assertThat(response.totalDistanceKm()).isEqualByComparingTo("14.25");
        // 11 min + 2 min pickup dwell + 22 min school dropoff = 35 min
        assertThat(response.totalDurationMinutes()).isEqualTo(35);
        assertThat(response.legs().get(1).distanceFromPreviousKm()).isEqualByComparingTo("4.85");
        assertThat(response.legs().get(2).distanceFromPreviousKm()).isEqualByComparingTo("9.40");
    }
}
