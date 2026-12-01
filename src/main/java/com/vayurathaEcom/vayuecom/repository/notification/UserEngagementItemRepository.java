package com.vayurathaEcom.vayuecom.repository.notification;

import com.vayurathaEcom.vayuecom.enitity.UserEngagementItem;
import com.vayurathaEcom.vayuecom.enums.ItemType;
import com.vayurathaEcom.vayuecom.enums.Source;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface UserEngagementItemRepository extends JpaRepository<UserEngagementItem,Long> {
    List<UserEngagementItem> findByUserIdAndSource(Long userId, Source source);
    @Query("""
            select i from UserEngagementItem i
            where i.source = :source and i.itemType = :type and i.addedAt <= :cutoff
            """)
    List<UserEngagementItem> findBySegment(
            @Param("source") Source source,
            @Param("type")ItemType itemType,
            @Param("cutoff") LocalDateTime cutoff
    );
}
