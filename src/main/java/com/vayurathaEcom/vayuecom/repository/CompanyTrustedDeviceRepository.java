package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.CompanyTrustedDevice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CompanyTrustedDeviceRepository extends JpaRepository<CompanyTrustedDevice, Long> {
    Optional<CompanyTrustedDevice> findByCompanyUser_IdAndDeviceId(Long companyUserId, String deviceId);
}