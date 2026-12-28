package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.ActivityLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long>, JpaSpecificationExecutor<ActivityLog> {

    @Query("select distinct a.module from ActivityLog a order by a.module")
    List<String> findModules();

    @Query("select a.staffId, max(a.staffName) from ActivityLog a where a.staffId is not null group by a.staffId order by max(a.staffName)")
    List<Object[]> findStaff();

    @Modifying
    @Query("delete from ActivityLog a where a.createdAt < :before")
    int deleteOlderThan(@Param("before") LocalDateTime before);
}
