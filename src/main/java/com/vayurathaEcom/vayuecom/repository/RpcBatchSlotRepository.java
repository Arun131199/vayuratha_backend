package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.RpcBatchSlot;
import com.vayurathaEcom.vayuecom.enums.SlotStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface RpcBatchSlotRepository
        extends JpaRepository<RpcBatchSlot, Long> {

    boolean existsByRpto_IdAndBatchDate(Long rptoId, LocalDate batchDate);

    boolean existsByRpto_Id(Long rptoId);

    List<RpcBatchSlot> findByRpto_IdOrderByBatchDateAsc(Long rptoId);

    List<RpcBatchSlot> findByRpto_IdAndBatchDateGreaterThanEqualAndStatusOrderByBatchDateAsc(
            Long rptoId, LocalDate date, SlotStatus status);

    List<RpcBatchSlot>
    findByBatchDateGreaterThanEqualAndStatusOrderByBatchDateAsc(
            LocalDate date,
            SlotStatus status
    );

    // Admin dashboard: every batch, oldest first
    List<RpcBatchSlot> findAllByOrderByBatchDateAsc();

    // All batches of one month (used to number them: Oct 01, Oct 02 ...)
    List<RpcBatchSlot> findByBatchDateBetweenOrderByBatchDateAsc(
            LocalDate start,
            LocalDate end
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT s
        FROM RpcBatchSlot s
        WHERE s.id = :slotId
    """)
    Optional<RpcBatchSlot> findSlotForUpdate(@Param("slotId") Long slotId
    );
}