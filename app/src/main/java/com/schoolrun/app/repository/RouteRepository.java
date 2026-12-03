package com.schoolrun.app.repository;

import com.schoolrun.app.model.Route;
import com.schoolrun.app.enums.TripType;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface RouteRepository extends JpaRepository<Route, Long> {

    List<Route> findByVehicle_VehicleId(Long vehicleId);

    Optional<Route> findByVehicle_VehicleIdAndTripTypeAndActiveTrue(
            Long vehicleId, TripType tripType);
}
