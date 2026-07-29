package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface CartRepository extends JpaRepository<CartItem,Long> {
    List<CartItem> findByUserId(Long userId);

    Optional<CartItem> findByUserIdAndServiceId(Long userId, Long serviceId);

    boolean existsByUserIdAndServiceId(Long userId, Long serviceId);

    long countByUserId(Long userId);

    @Modifying
    @Transactional
    @Query("DELETE FROM CartItem c " +"WHERE c.userId = :userId") void deleteByUserId(@Param("userId") Long userId);

    @Modifying
    @Transactional
    @Query("DELETE FROM CartItem c " +"WHERE c.userId = :userId " +"AND c.service.id = :serviceId")
    void deleteByUserIdAndServiceId(@Param("userId") Long userId,@Param("serviceId") Long serviceId);


}
