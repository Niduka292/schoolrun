package com.schoolrun.app.dto;

import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;
import java.time.LocalTime;

public final class SchoolDtos {

    private SchoolDtos() {
    }

    public record SchoolResponse(
            Long schoolId,
            String name,
            String address,
            BigDecimal latitude,
            BigDecimal longitude,
            LocalTime defaultStartTime,
            LocalTime defaultEndTime,
            boolean active
    ) {
    }

    public record CreateSchoolRequest(
            @NotBlank String name,
            @NotBlank String address,
            BigDecimal latitude,
            BigDecimal longitude,
            LocalTime defaultStartTime,
            LocalTime defaultEndTime
    ) {
    }

    public record UpdateSchoolRequest(
            String name,
            String address,
            BigDecimal latitude,
            BigDecimal longitude,
            LocalTime defaultStartTime,
            LocalTime defaultEndTime,
            Boolean active
    ) {
    }
}
