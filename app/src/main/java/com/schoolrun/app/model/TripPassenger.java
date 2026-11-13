package com.schoolrun.app.model;

import com.schoolrun.app.enums.PassengerTripStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "trip_passengers",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_trip_passenger",
                        columnNames = {"trip_id", "passenger_id"}
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
public class TripPassenger extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long tripPassengerId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "passenger_id", nullable = false)
    private PassengerProfile passenger;

    @Enumerated(EnumType.STRING)
    @Column(name = "travel_status", nullable = false)
    private PassengerTripStatus travelStatus;

    private LocalDateTime pickupTime;

    private LocalDateTime dropoffTime;
}

