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
    /** Counts one try. Returns 0 when the limit is reached; the row lock makes parallel guesses wait in line. */
    @Modifying
    @Transactional
    @org.springframework.data.jpa.repository.Query("update UserOtp o set o.attempts = coalesce(o.attempts, 0) + 1 where o.id = :id and coalesce(o.attempts, 0) < :max")
    int countAttempt(@org.springframework.data.repository.query.Param("id") Long id,
                     @org.springframework.data.repository.query.Param("max") int max);

    @Modifying
    @Transactional
    @org.springframework.data.jpa.repository.Query("update UserOtp o set o.verified = true where o.id = :id")
    int markVerified(@org.springframework.data.repository.query.Param("id") Long id);

    @Modifying
    @Transactional
    int deleteByIdentifierAndOtpType(
      String identifier,
      OtpType otpType
    );
}
