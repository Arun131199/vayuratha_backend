package com.vayurathaEcom.vayuecom.repository.course;

import com.vayurathaEcom.vayuecom.enitity.CourseBatchSlot;
import com.vayurathaEcom.vayuecom.enums.SlotStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface CourseBatchSlotRepository extends JpaRepository<CourseBatchSlot, Long> {
    boolean existsByCourse_IdAndStartDate(Long courseId, LocalDate startDate);
    List<CourseBatchSlot> findAllByOrderByStartDateAsc();
    List<CourseBatchSlot> findByCourse_IdOrderByStartDateAsc(Long courseId);
    List<CourseBatchSlot> findByCourse_IdAndStartDateGreaterThanEqualAndStatusOrderByStartDateAsc(
            Long courseId,
            LocalDate date,
            SlotStatus status
    );
    List<CourseBatchSlot> findByStartDateGreaterThanEqualAndStatusOrderByStartDateAsc(LocalDate date, SlotStatus status);
    List<CourseBatchSlot> findByCourse_IdAndStartDateBetweenOrderByStartDateAsc(
            Long courseId,
            LocalDate start,
            LocalDate end
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM CourseBatchSlot s WHERE s.id = :slotId")
    Optional<CourseBatchSlot> findSlotForUpdate(@Param("slotId") Long slotId);
}