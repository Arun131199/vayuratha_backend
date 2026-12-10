package com.vayurathaEcom.vayuecom.repository.pilot;

import com.vayurathaEcom.vayuecom.enitity.pilot.PilotTrainingSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface PilotTrainingSessionRepository extends JpaRepository<PilotTrainingSession, Long> {
    List<PilotTrainingSession> findByActiveTrueAndStartsAtAfterOrderByStartsAtAsc(LocalDateTime after);
    List<PilotTrainingSession> findAllByOrderByStartsAtDesc();
}
