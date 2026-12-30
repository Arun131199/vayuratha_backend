package com.vayurathaEcom.vayuecom.repository.pilot;

import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enums.pilots.DroneUinStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotStatus;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotTrainingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PilotRepository extends JpaRepository<Pilot, Long> {

    Optional<Pilot> findByMobile(String mobile);

    boolean existsByMobile(String mobile);

    boolean existsByIdAndDeletionRequestedAtIsNotNull(Long id);

    @Query("select p.id from Pilot p where p.deletionRequestedAt <= :before order by p.id")
    List<Long> findIdsToDelete(@Param("before") java.time.LocalDateTime before);

    Optional<Pilot> findByEmailVerifyTokenHash(String hash);

    @Query("select distinct p from Pilot p left join fetch p.specialities where p.id = :id")
    Optional<Pilot> findWithSpecialitiesById(@Param("id") Long id);

    /** One at a time per pilot, so two quick taps cannot accept two jobs for the same slot. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pilot p where p.id = :id")
    Optional<Pilot> findByIdForUpdate(@Param("id") Long id);

    @Query("select distinct p from Pilot p left join fetch p.specialities where p.status = :status")
    List<Pilot> findAllWithSpecialitiesByStatus(@Param("status") PilotStatus status);

    @Query("select distinct p from Pilot p left join fetch p.specialities order by p.createdAt desc")
    List<Pilot> findAllWithSpecialities();

    long countByTrainingSessionIdAndTrainingStatusIn(Long sessionId, Collection<PilotTrainingStatus> statuses);

    boolean existsByDroneUinIgnoreCaseAndDroneUinStatusAndIdNot(String droneUin, DroneUinStatus status, Long id);
}
