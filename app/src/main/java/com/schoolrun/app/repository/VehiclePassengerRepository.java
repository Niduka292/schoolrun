package com.schoolrun.app.repository;

import com.schoolrun.app.model.VehiclePassenger;
import com.schoolrun.app.enums.AssignmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface VehiclePassengerRepository
        extends JpaRepository<VehiclePassenger, Long> {

    List<VehiclePassenger> findByVehicle_VehicleId(Long vehicleId);

    List<VehiclePassenger> findByVehicle_VehicleIdAndStatus(
            Long vehicleId, AssignmentStatus status);

    Optional<VehiclePassenger> findByPassenger_PassengerIdAndStatus(
            Long passengerId, AssignmentStatus status);

    long countByVehicle_VehicleIdAndStatus(Long vehicleId, AssignmentStatus status);

    Optional<VehiclePassenger> findByVehicle_VehicleIdAndPassenger_PassengerIdAndStatus(
            Long vehicleId, Long passengerId, AssignmentStatus status);
}
