package com.schoolrun.app.repository;

import com.schoolrun.app.model.Trip;
import com.schoolrun.app.enums.TripType;
import com.schoolrun.app.enums.TripStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;

public interface TripRepository extends JpaRepository<Trip, Long> {

    List<Trip> findByVehicle_VehicleId(Long vehicleId);

    List<Trip> findByVehicle_VehicleIdAndTripDate(
            Long vehicleId, LocalDate tripDate);

    List<Trip> findByDriver_UserId(Long driverId);

    List<Trip> findByVehicle_VehicleIdAndTripDateAndTripType(
            Long vehicleId, LocalDate tripDate, TripType tripType);

    List<Trip> findByStatus(TripStatus status);
}
