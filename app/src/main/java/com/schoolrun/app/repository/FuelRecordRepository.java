package com.schoolrun.app.repository;

import com.schoolrun.app.model.FuelRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface FuelRecordRepository
        extends JpaRepository<FuelRecord, Long> {

    List<FuelRecord> findByVehicle_VehicleIdOrderByRecordedAtDesc(
            Long vehicleId);

    List<FuelRecord> findByVehicle_VehicleIdOrderByRecordedAtAsc(
            Long vehicleId);
}
