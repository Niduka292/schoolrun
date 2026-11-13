package com.schoolrun.app.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "vehicle_schools",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_vehicle_school",
                        columnNames = {"vehicle_id", "school_id"}
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
public class VehicleSchool extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long vehicleSchoolId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "school_id", nullable = false)
    private School school;

    @Column(nullable = false)
    private boolean active = true;
}
