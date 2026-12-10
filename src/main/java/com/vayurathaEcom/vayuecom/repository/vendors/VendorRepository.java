package com.vayurathaEcom.vayuecom.repository.vendors;

import com.vayurathaEcom.vayuecom.enitity.ventors.Vendor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VendorRepository extends JpaRepository<Vendor,Long> {
    Optional<Vendor> findByEmail(String email);
    boolean existsByEmail(String email);
    List<Vendor> findByStatus(String status);
}
