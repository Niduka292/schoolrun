package com.schoolrun.app.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "passenger_profiles")
@Getter
@Setter
public class PassengerProfile extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long passengerId;

    @Column(name = "student_code", nullable = false, unique = true, length = 16)
    private String studentCode;

    @Size(max = 150)
    @Column(name = "student_name", length = 150)
    private String studentName;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "school_id", nullable = false)
    private School school;

    @NotBlank
    @Size(max = 30)
    @Column(length = 30)
    private String grade;

    @NotBlank
    @Column(name = "pickup_address", nullable = false)
    private String pickupAddress;

    @Column(name = "pickup_latitude", precision = 10, scale = 7)
    private BigDecimal pickupLatitude;

    @Column(name = "pickup_longitude", precision = 10, scale = 7)
    private BigDecimal pickupLongitude;

    @Column(nullable = false)
    private boolean defaultMorningTravel = true;

    @Column(nullable = false)
    private boolean defaultAfternoonTravel = true;

    public String getDisplayName() {
        if (studentName != null && !studentName.isBlank()) {
            return studentName.trim();
        }
        if (user != null) {
            return (user.getFirstName() + " " + user.getLastName()).trim();
        }
        return "Student #" + passengerId;
    }
}
