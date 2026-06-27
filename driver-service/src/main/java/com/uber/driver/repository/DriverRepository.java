package com.uber.driver.repository;

import com.uber.driver.entity.Driver;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DriverRepository extends JpaRepository<Driver, String> {
    Optional<Driver> findByPhone(String phone);
    List<Driver> findByStatus(Driver.DriverStatus status);
    List<Driver> findByStatusAndVehicleType(Driver.DriverStatus status, String vehicleType);
}
