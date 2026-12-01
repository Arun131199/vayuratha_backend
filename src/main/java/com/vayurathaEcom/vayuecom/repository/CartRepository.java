package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.CartItem;
import com.vayurathaEcom.vayuecom.enums.CartItemType;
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
    List<CartItem> findByUserIdOrderByAddedAtDesc(Long userId);
    Optional<CartItem> findByUserIdAndItemTypeAndItemId(Long userId, CartItemType itemType, Long itemId);
    boolean existsByUserIdAndItemTypeAndItemId(Long userId, CartItemType itemType, Long itemId);
    long countByUserId(Long userId);
    @Modifying
    @Query("DELETE FROM CartItem c WHERE c.userId = :userId")
    void deleteByUserId(@Param("userId") Long userId);
    @Modifying
    @Query("""
        DELETE FROM CartItem c
        WHERE c.userId = :userId
        AND c.itemType = :itemType
        AND c.itemId = :itemId
    """)
    void deleteCartItem(
            @Param("userId") Long userId,
            @Param("itemType") CartItemType itemType,
            @Param("itemId") Long itemId
    );


}
