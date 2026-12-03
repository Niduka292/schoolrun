package com.schoolrun.app.controller;

import com.schoolrun.app.dto.SchoolDtos.*;
import com.schoolrun.app.security.CustomUserDetails;
import com.schoolrun.app.service.SchoolService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/schools")
public class SchoolController {

    private final SchoolService schoolService;

    public SchoolController(SchoolService schoolService) {
        this.schoolService = schoolService;
    }

    @GetMapping
    public ResponseEntity<List<SchoolResponse>> searchSchools(
            @RequestParam(value = "search", required = false) String search
    ) {
        return ResponseEntity.ok(schoolService.searchSchools(search));
    }

    @GetMapping("/{schoolId}")
    public ResponseEntity<SchoolResponse> getSchoolById(@PathVariable Long schoolId) {
        return ResponseEntity.ok(schoolService.getSchoolById(schoolId));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SchoolResponse> createSchool(
            @Valid @RequestBody CreateSchoolRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(schoolService.createSchool(request, currentUser.getUserId()));
    }

    @PatchMapping("/{schoolId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SchoolResponse> updateSchool(
            @PathVariable Long schoolId,
            @Valid @RequestBody UpdateSchoolRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(schoolService.updateSchool(schoolId, request, currentUser.getUserId()));
    }
}
