package com.schoolrun.app.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "fuel_records",
        indexes = {
                @Index(name = "idx_fuel_vehicle_recorded", columnList = "vehicle_id, recorded_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class FuelRecord extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long fuelRecordId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    @NotNull
    @Column(name = "recorded_at", nullable = false)
    private LocalDateTime recordedAt;

    @NotNull
    @Positive
    @Column(name = "fuel_added_litres", nullable = false, precision = 10, scale = 2)
    private BigDecimal fuelAddedLitres;

    @NotNull
    @PositiveOrZero
    @Column(name = "odometer_reading", nullable = false, precision = 12, scale = 2)
    private BigDecimal odometerReading;

    @Column(name = "is_full_tank", nullable = false)
    private boolean fullTank;
}

