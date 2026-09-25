package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.CompanyLoginSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyLoginSessionRepository extends JpaRepository<CompanyLoginSession, Long> {
    List<CompanyLoginSession> findByCompanyUser_IdOrderByLoginAtDesc(Long companyUserId);
    Optional<CompanyLoginSession> findFirstByCompanyUser_IdAndLogoutAtIsNullOrderByLoginAtDesc(Long companyUserId);
}