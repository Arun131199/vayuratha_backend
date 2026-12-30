package com.vayurathaEcom.vayuecom.repository;


import com.vayurathaEcom.vayuecom.enitity.ReferralCodeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralCodeRepository extends JpaRepository<ReferralCodeEntity,Long> {
    Optional<ReferralCodeEntity> findByUserId(Long userId);
    List<ReferralCodeEntity> findByUserIdIn(Collection<Long> userIds);
    Optional<ReferralCodeEntity> findByCodeIgnoreCase(String code);
    boolean existsByCode(String code);
}
