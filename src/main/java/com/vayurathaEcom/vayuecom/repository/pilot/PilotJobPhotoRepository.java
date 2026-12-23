package com.vayurathaEcom.vayuecom.repository.pilot;

import com.vayurathaEcom.vayuecom.enitity.pilot.PilotJobPhoto;
import com.vayurathaEcom.vayuecom.enums.pilots.JobPhotoStage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PilotJobPhotoRepository extends JpaRepository<PilotJobPhoto, Long> {

    List<PilotJobPhoto> findByEnrollmentIdAndPilotIdOrderById(Long enrollmentId, Long pilotId);

    long countByEnrollmentIdAndPilotIdAndStage(Long enrollmentId, Long pilotId, JobPhotoStage stage);
}
