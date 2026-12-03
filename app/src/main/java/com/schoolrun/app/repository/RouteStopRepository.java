package com.schoolrun.app.repository;

import com.schoolrun.app.model.RouteStop;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RouteStopRepository
        extends JpaRepository<RouteStop, Long> {

    List<RouteStop> findByRoute_RouteIdOrderBySequenceNumberAsc(
            Long routeId);

    void deleteByRoute_RouteId(Long routeId);
}
