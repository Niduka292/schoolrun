package com.schoolrun.app.repository;

import com.schoolrun.app.model.TripStop;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TripStopRepository
        extends JpaRepository<TripStop, Long> {

    List<TripStop> findByTrip_TripIdOrderBySequenceNumberAsc(
            Long tripId);
}
