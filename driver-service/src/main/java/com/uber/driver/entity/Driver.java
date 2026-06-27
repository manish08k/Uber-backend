package com.uber.driver.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "drivers", indexes = {
    @Index(name = "idx_driver_status", columnList = "status"),
    @Index(name = "idx_driver_vehicle_type", columnList = "vehicle_type")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Driver {

    @Id
    private String id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String phone;

    @Column(unique = true)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DriverStatus status;

    @Column(name = "vehicle_type")
    private String vehicleType;

    @Column(name = "vehicle_plate")
    private String vehiclePlate;

    @Column(name = "vehicle_model")
    private String vehicleModel;

    @Column(name = "vehicle_color")
    private String vehicleColor;

    @Column(name = "vehicle_year")
    private int vehicleYear;

    @Column(name = "license_number")
    private String licenseNumber;

    @Column(name = "profile_photo_url")
    private String profilePhotoUrl;

    @Column(name = "average_rating")
    private double averageRating = 5.0;

    @Column(name = "total_trips")
    private int totalTrips;

    @Column(name = "acceptance_rate")
    private double acceptanceRate = 1.0;

    @Column(name = "is_verified")
    private boolean isVerified;

    @Column(name = "stripe_account_id")
    private String stripeAccountId;

    @CreationTimestamp
    @Column(name = "created_at")
    private Instant createdAt;

    public enum DriverStatus {
        OFFLINE, ONLINE, ON_TRIP, SUSPENDED
    }
}
