package com.vayurathaEcom.vayuecom.repository.pilot;

import com.vayurathaEcom.vayuecom.enitity.pilot.PilotDocument;
import com.vayurathaEcom.vayuecom.enums.pilots.PilotDocumentType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PilotDocumentRepository extends JpaRepository<PilotDocument, Long> {
    List<PilotDocument> findByPilotId(Long pilotId);
    Optional<PilotDocument> findByPilotIdAndType(Long pilotId, PilotDocumentType type);
}