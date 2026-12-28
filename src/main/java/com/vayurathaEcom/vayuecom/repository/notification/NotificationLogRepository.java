package com.vayurathaEcom.vayuecom.repository.notification;

import com.vayurathaEcom.vayuecom.enitity.NotificationLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {

    List<NotificationLog> findTop50ByUserIdAndCreatedAtAfterOrderByIdDesc(Long userId, LocalDateTime since);

    @Query("""
            select l.userId, max(l.createdAt) from NotificationLog l
            where l.segment = :segment and l.userId in :userIds
            group by l.userId
            """)
    List<Object[]> lastNotified(@Param("segment") String segment,
                                @Param("userIds") Collection<Long> userIds);

    @Query("""
            select l.userId, l.createdAt from NotificationLog l
            where l.segment = :segment and l.userId in :userIds and l.createdAt >= :since
            """)
    List<Object[]> recent(@Param("segment") String segment,
                          @Param("userIds") Collection<Long> userIds,
                          @Param("since") LocalDateTime since);

    @Query("""
            select l.userId, count(l) from NotificationLog l
            where l.userId in :userIds and l.sentBy = :sentBy and l.createdAt >= :since
            group by l.userId
            """)
    List<Object[]> countBySender(@Param("userIds") Collection<Long> userIds,
                                 @Param("sentBy") String sentBy,
                                 @Param("since") LocalDateTime since);
}