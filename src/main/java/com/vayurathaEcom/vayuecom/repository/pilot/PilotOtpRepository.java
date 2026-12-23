package com.vayurathaEcom.vayuecom.repository.pilot;

import com.vayurathaEcom.vayuecom.enitity.pilot.PilotOtp;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotOtpPurpose;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Optional;

public interface PilotOtpRepository extends JpaRepository<PilotOtp, Long> {
    Optional<PilotOtp> findTopByMobileAndPurposeOrderByCreatedAtDesc(String mobile, PilotOtpPurpose purpose);
    long countByMobileAndCreatedAtAfter(String mobile, LocalDateTime after);

    void deleteByMobile(String mobile);
}
