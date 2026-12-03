package com.schoolrun.app.dto;

import com.schoolrun.app.enums.AssignmentStatus;
import com.schoolrun.app.enums.FuelType;
import com.schoolrun.app.enums.VehicleStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class VehicleDtos {

    private VehicleDtos() {
    }

    /**
     * Discovery-safe DTO for public school search.
     * Deliberately excludes private passenger lists, exact pickup coordinates, and operational route stops (FR-014, FR-015).
     */
    public record VehiclePublicResponse(
            Long vehicleId,
            String registrationNumber,
            String vehicleType,
            String make,
            String model,
            Integer year,
            Integer capacity,
            int activePassengers,
            int availableSeats,
            VehicleStatus status,
            String ownerName,
            String contactPhone,
            List<SchoolSummary> schoolsServed
    ) {
    }

    public record SchoolSummary(
            Long schoolId,
            String name,
            String address
    ) {
    }

    public record VehicleResponse(
            Long vehicleId,
            Long ownerId,
            String ownerName,
            String ownerPhone,
            String registrationNumber,
            String vehicleType,
            String make,
            String model,
            Integer year,
            Integer capacity,
            int activePassengers,
            int availableSeats,
            FuelType fuelType,
            BigDecimal tankCapacity,
            BigDecimal baselineFuelEfficiency,
            VehicleStatus status,
            String startAddress,
            BigDecimal startLatitude,
            BigDecimal startLongitude,
            List<SchoolSummary> schoolsServed
    ) {
    }

    public record CreateVehicleRequest(
            @NotBlank String registrationNumber,
            @NotBlank String vehicleType,
            String make,
            String model,
            Integer year,
            @NotNull @Positive Integer capacity,
            @NotNull FuelType fuelType,
            @Positive BigDecimal tankCapacity,
            @Positive BigDecimal baselineFuelEfficiency,
            String startAddress,
            BigDecimal startLatitude,
            BigDecimal startLongitude
    ) {
    }

    public record UpdateVehicleRequest(
            String vehicleType,
            String make,
            String model,
            Integer year,
            @Positive Integer capacity,
            FuelType fuelType,
            @Positive BigDecimal tankCapacity,
            @Positive BigDecimal baselineFuelEfficiency,
            VehicleStatus status,
            String startAddress,
            BigDecimal startLatitude,
            BigDecimal startLongitude
    ) {
        public UpdateVehicleRequest(
                String vehicleType,
                String make,
                String model,
                Integer year,
                Integer capacity,
                FuelType fuelType,
                BigDecimal tankCapacity,
                BigDecimal baselineFuelEfficiency,
                VehicleStatus status
        ) {
            this(vehicleType, make, model, year, capacity, fuelType, tankCapacity, baselineFuelEfficiency, status, null, null, null);
        }
    }

    public record UpdateStartLocationRequest(
            String startAddress,
            BigDecimal startLatitude,
            BigDecimal startLongitude
    ) {
    }

    public record AssignSchoolRequest(
            @NotNull Long schoolId
    ) {
    }

    public record VehicleSchoolResponse(
            Long vehicleSchoolId,
            Long vehicleId,
            Long schoolId,
            String schoolName,
            String schoolAddress,
            boolean active
    ) {
    }

    public record AssignPassengerRequest(
            Long passengerId,
            String studentCode,
            LocalDate joinedDate
    ) {
        public AssignPassengerRequest(Long passengerId, LocalDate joinedDate) {
            this(passengerId, null, joinedDate);
        }
    }

    public record VehiclePassengerResponse(
            Long vehiclePassengerId,
            Long vehicleId,
            Long passengerId,
            String studentCode,
            String passengerName,
            String contactPhone,
            Long schoolId,
            String schoolName,
            String grade,
            String pickupAddress,
            BigDecimal pickupLatitude,
            BigDecimal pickupLongitude,
            AssignmentStatus status,
            LocalDate joinedDate,
            LocalDate leftDate
    ) {
    }

    public record VehicleDailyTravelStatusResponse(
            Long passengerId,
            String passengerName,
            String grade,
            Long schoolId,
            String schoolName,
            String pickupAddress,
            BigDecimal pickupLatitude,
            BigDecimal pickupLongitude,
            LocalDate travelDate,
            boolean morningTravel,
            boolean afternoonTravel,
            boolean isDefault
    ) {
    }

    public record PagedVehicleDiscoveryResponse(
            List<VehiclePublicResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
    }
}
