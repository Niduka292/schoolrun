package com.schoolrun.app.service;

import com.schoolrun.app.dto.SchoolDtos.*;
import com.schoolrun.app.exception.ResourceNotFoundException;
import com.schoolrun.app.model.School;
import com.schoolrun.app.repository.SchoolRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SchoolService {

    private static final Logger log = LoggerFactory.getLogger(SchoolService.class);

    private final SchoolRepository schoolRepository;
    private final RoadRoutingService roadRoutingService;

    @Autowired
    public SchoolService(SchoolRepository schoolRepository, RoadRoutingService roadRoutingService) {
        this.schoolRepository = schoolRepository;
        this.roadRoutingService = roadRoutingService;
    }

    public SchoolService(SchoolRepository schoolRepository) {
        this(schoolRepository, new RoadRoutingService("https://router.project-osrm.org", "https://nominatim.openstreetmap.org", false));
    }

    @Transactional(readOnly = true)
    public List<SchoolResponse> searchSchools(String search) {
        List<School> schools;
        if (search == null || search.isBlank()) {
            schools = schoolRepository.findByActiveTrue();
        } else {
            schools = schoolRepository.findByNameContainingIgnoreCaseAndActiveTrue(search.trim());
        }
        return schools.stream().map(SchoolService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public SchoolResponse getSchoolById(Long schoolId) {
        School school = schoolRepository.findById(schoolId)
                .orElseThrow(() -> new ResourceNotFoundException("School not found: " + schoolId));
        return toResponse(school);
    }

    @Transactional
    public SchoolResponse createSchool(CreateSchoolRequest request, Long adminUserId) {
        School school = new School();
        school.setName(request.name().trim());
        school.setAddress(request.address().trim());
        if (request.latitude() != null && request.longitude() != null) {
            school.setLatitude(request.latitude());
            school.setLongitude(request.longitude());
        } else {
            roadRoutingService.geocodeAddress(request.name().trim() + ", " + request.address().trim())
                    .or(() -> roadRoutingService.geocodeAddress(request.address().trim()))
                    .ifPresent(coords -> {
                        school.setLatitude(coords.latitude());
                        school.setLongitude(coords.longitude());
                    });
        }
        school.setDefaultStartTime(request.defaultStartTime());
        school.setDefaultEndTime(request.defaultEndTime());
        school.setActive(true);

        School saved = schoolRepository.save(school);
        log.info("AUDIT_ADMIN adminUserId={} created schoolId={} name={}", adminUserId, saved.getSchoolId(), saved.getName());
        return toResponse(saved);
    }

    @Transactional
    public SchoolResponse updateSchool(Long schoolId, UpdateSchoolRequest request, Long adminUserId) {
        School school = schoolRepository.findById(schoolId)
                .orElseThrow(() -> new ResourceNotFoundException("School not found: " + schoolId));

        if (request.name() != null && !request.name().isBlank()) {
            school.setName(request.name().trim());
        }
        if (request.address() != null && !request.address().isBlank()) {
            school.setAddress(request.address().trim());
        }
        if (request.latitude() != null) {
            school.setLatitude(request.latitude());
        }
        if (request.longitude() != null) {
            school.setLongitude(request.longitude());
        }
        if (request.defaultStartTime() != null) {
            school.setDefaultStartTime(request.defaultStartTime());
        }
        if (request.defaultEndTime() != null) {
            school.setDefaultEndTime(request.defaultEndTime());
        }
        if (request.active() != null) {
            school.setActive(request.active());
        }

        School saved = schoolRepository.save(school);
        log.info("AUDIT_ADMIN adminUserId={} updated schoolId={}", adminUserId, saved.getSchoolId());
        return toResponse(saved);
    }

    public static SchoolResponse toResponse(School school) {
        return new SchoolResponse(
                school.getSchoolId(),
                school.getName(),
                school.getAddress(),
                school.getLatitude(),
                school.getLongitude(),
                school.getDefaultStartTime(),
                school.getDefaultEndTime(),
                school.isActive()
        );
    }
}
