package com.schoolrun.app.repository;

import com.schoolrun.app.model.TripPassenger;
import com.schoolrun.app.enums.PassengerTripStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface TripPassengerRepository
        extends JpaRepository<TripPassenger, Long> {

    List<TripPassenger> findByTrip_TripId(Long tripId);

    Optional<TripPassenger> findByTrip_TripIdAndPassenger_PassengerId(
            Long tripId, Long passengerId);

    List<TripPassenger> findByTrip_TripIdAndTravelStatus(
            Long tripId, PassengerTripStatus status);
}
