package com.schoolrun.app.repository;

import com.schoolrun.app.model.VehicleSchool;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface VehicleSchoolRepository
        extends JpaRepository<VehicleSchool, Long> {

    List<VehicleSchool> findByVehicle_VehicleId(Long vehicleId);

    List<VehicleSchool> findByVehicle_VehicleIdAndActiveTrue(Long vehicleId);

    List<VehicleSchool> findBySchool_SchoolIdAndActiveTrue(Long schoolId);

    Optional<VehicleSchool> findByVehicle_VehicleIdAndSchool_SchoolId(
            Long vehicleId, Long schoolId);

    boolean existsByVehicle_VehicleIdAndSchool_SchoolIdAndActiveTrue(
            Long vehicleId, Long schoolId);
}
