package com.schoolrun.app.model;

import com.schoolrun.app.enums.StopStatus;
import com.schoolrun.app.enums.StopType;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "trip_stops",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_trip_stop_sequence",
                        columnNames = {"trip_id", "sequence_number"}
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
public class TripStop extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long tripStopId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    @NotNull
    @PositiveOrZero
    @Column(name = "sequence_number", nullable = false)
    private Integer sequenceNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "stop_type", nullable = false)
    private StopType stopType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "passenger_id")
    private PassengerProfile passenger;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "school_id")
    private School school;

    @Column(precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(precision = 10, scale = 7)
    private BigDecimal longitude;

    private LocalDateTime estimatedArrivalTime;

    private LocalDateTime actualArrivalTime;

    private BigDecimal distanceFromPrevious;

    private Integer estimatedDurationFromPreviousMinutes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StopStatus status;
}
