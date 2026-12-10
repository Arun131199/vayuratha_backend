package com.vayurathaEcom.vayuecom.repository.pilot;

import com.vayurathaEcom.vayuecom.enitity.pilot.JobReview;
import com.vayurathaEcom.vayuecom.enums.pilots.ReviewerRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface JobReviewRepository extends JpaRepository<JobReview,Long> {
    Optional<JobReview> findByEnrollmentIdAndReviewer(Long enrollmentId, ReviewerRole reviewer);

    List<JobReview> findByPilotIdAndReviewerOrderByCreatedAtDesc(Long pilotId, ReviewerRole reviewer);

    @Query("select avg(r.rating) from JobReview r where lower(r.customerEmail) = lower(:email) and r.reviewer = :reviewer")
    Double averageForCustomer(@Param("email") String email, @Param("reviewer") ReviewerRole reviewer);
}
