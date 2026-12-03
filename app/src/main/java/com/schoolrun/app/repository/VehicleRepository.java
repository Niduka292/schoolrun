package com.schoolrun.app.repository;

import com.schoolrun.app.model.Vehicle;
import com.schoolrun.app.enums.VehicleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    List<Vehicle> findByOwner_UserId(Long ownerId);

    List<Vehicle> findByStatus(VehicleStatus status);

    Optional<Vehicle> findByRegistrationNumber(String registrationNumber);

    boolean existsByRegistrationNumber(String registrationNumber);
}
