
package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.WishlistItem;
import com.vayurathaEcom.vayuecom.enums.WishlistItemType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WishlistRepository extends JpaRepository<WishlistItem, Long> {
    List<WishlistItem> findByUserId(Long userId);
    List<WishlistItem> findByUserIdOrderByAddedAtDesc(Long userId);
    Optional<WishlistItem> findByUserIdAndItemTypeAndItemId(Long userId, WishlistItemType itemType, Long itemId);
    boolean existsByUserIdAndItemTypeAndItemId(Long userId, WishlistItemType itemType, Long itemId);
    long countByUserId(Long userId);
    void deleteByUserId(Long userId);
}
