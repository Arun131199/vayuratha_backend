package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.WishlistItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface WishlistRepository extends JpaRepository<WishlistItem,Long> {
    List<WishlistItem> findByUserId(Long userId);
    boolean existsByUserIdAndServiceEntity_Id(Long userId, Long serviceId);
    Optional<WishlistItem> findByUserIdAndServiceEntity_Id(Long userId, Long serviceId);
    long countByUserId(Long userId);
    long countByServiceEntity_Id(Long serviceId);

    @Modifying
    @Transactional
    @Query("DELETE FROM WishlistItem w " +"WHERE w.userId = :userId")
    void deleteByUserId(@Param("userId") Long userId);

    @Query("SELECT COUNT(w) FROM WishlistItem w " +"WHERE w.serviceEntity.id = :serviceId")
    long countByServiceId(@Param("serviceId") Long serviceId);
}
