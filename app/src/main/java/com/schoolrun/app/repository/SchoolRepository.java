package com.schoolrun.app.repository;

import com.schoolrun.app.model.School;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SchoolRepository extends JpaRepository<School, Long> {

    List<School> findByNameContainingIgnoreCase(String name);

    List<School> findByActiveTrue();

    List<School> findByNameContainingIgnoreCaseAndActiveTrue(String name);
}