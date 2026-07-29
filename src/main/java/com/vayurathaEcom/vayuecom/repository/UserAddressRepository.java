package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.AddressEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserAddressRepository extends JpaRepository<AddressEntity,Long> {
    List<AddressEntity> findByUserIdOrderByIsDefaultDescCreatedAtDesc(Long userId);
    Optional<AddressEntity> findByUserIdAndIsDefaultTrue(Long userId);
    long countByUserId(Long userId);
    Optional<AddressEntity> findByIdAndUserId(Long addressId, Long userId);

    @Modifying
    @Transactional
    @Query("UPDATE AddressEntity a SET " +
            "a.isDefault = false WHERE " +
            "a.userId = :userId")
    void resetAllDefaults(@Param("userId") Long userId);
}
