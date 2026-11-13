package com.schoolrun.app.model;

import com.schoolrun.app.enums.AssignmentStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(
        name = "vehicle_passengers",
        indexes = {
                @Index(name = "idx_vp_passenger", columnList = "passenger_id"),
                @Index(name = "idx_vp_vehicle", columnList = "vehicle_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class VehiclePassenger extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long vehiclePassengerId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "passenger_id", nullable = false)
    private PassengerProfile passenger;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AssignmentStatus status;

    private LocalDate joinedDate;

    private LocalDate leftDate;
}

