package com.schoolrun.app.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(
        name = "daily_travel_statuses",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_passenger_travel_date",
                        columnNames = {"passenger_id", "travel_date"}
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
public class DailyTravelStatus extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long travelStatusId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "passenger_id", nullable = false)
    private PassengerProfile passenger;

    @NotNull
    @Column(name = "travel_date", nullable = false)
    private LocalDate travelDate;

    @Column(name = "morning_travel", nullable = false)
    private boolean morningTravel = true;

    @Column(name = "afternoon_travel", nullable = false)
    private boolean afternoonTravel = true;
}
