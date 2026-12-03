package com.schoolrun.app.repository;

import com.schoolrun.app.model.DailyTravelStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DailyTravelStatusRepository
        extends JpaRepository<DailyTravelStatus, Long> {

    Optional<DailyTravelStatus> findByPassenger_PassengerIdAndTravelDate(
            Long passengerId, LocalDate travelDate);

    List<DailyTravelStatus> findByTravelDate(LocalDate travelDate);

    List<DailyTravelStatus> findByPassenger_PassengerIdInAndTravelDate(
            List<Long> passengerIds, LocalDate travelDate);
}
