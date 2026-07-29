package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.UserOtp;
import com.vayurathaEcom.vayuecom.enums.OtpType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
public interface UserOtpRepository extends JpaRepository<UserOtp,Long> {
    Optional<UserOtp> findTopByIdentifierAndOtpTypeOrderByCreatedAtDesc(
            String identifier,
            OtpType otpType
    );
    @Modifying
    @Transactional
    int deleteByIdentifierAndOtpType(
      String identifier,
      OtpType otpType
    );
}
