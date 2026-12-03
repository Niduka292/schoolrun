package com.schoolrun.app.repository;

import com.schoolrun.app.model.PassengerProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface PassengerProfileRepository
        extends JpaRepository<PassengerProfile, Long> {

    Optional<PassengerProfile> findByUser_UserId(Long userId);

    boolean existsByUser_UserId(Long userId);

    Optional<PassengerProfile> findByStudentCode(String studentCode);

    boolean existsByStudentCode(String studentCode);

    // Find passengers belonging to a particular school
    // Additional queries can be added when needed.
}
