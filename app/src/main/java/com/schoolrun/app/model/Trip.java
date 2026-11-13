package com.schoolrun.app.model;

import com.schoolrun.app.enums.TripStatus;
import com.schoolrun.app.enums.TripType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(
        name = "trips",
        indexes = {
                @Index(name = "idx_trip_vehicle_date", columnList = "vehicle_id, trip_date"),
                @Index(name = "idx_trip_driver", columnList = "driver_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class Trip extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long tripId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "driver_id", nullable = false)
    private User driver;

    @Column(name = "trip_date", nullable = false)
    private LocalDate tripDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "trip_type", nullable = false)
    private TripType tripType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TripStatus status;

    private LocalTime plannedStartTime;

    private LocalDateTime actualStartTime;

    private LocalDateTime actualEndTime;

    private BigDecimal estimatedDistance;

    private Integer estimatedDurationMinutes;

    private BigDecimal actualDistance;

    private Integer actualDurationMinutes;

    private BigDecimal estimatedFuelConsumption;

    private BigDecimal actualFuelConsumption;

    private LocalDateTime confirmedAt;
}

