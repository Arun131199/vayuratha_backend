package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.services.ServiceEnrollment;
import com.vayurathaEcom.vayuecom.enums.EnrollmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ServiceEnrollmentRepository extends JpaRepository<ServiceEnrollment,Long>, JpaSpecificationExecutor<ServiceEnrollment> {
    Optional<ServiceEnrollment>findByServiceEnrollmentId(String id);

    boolean existsByEmail(String email);

    boolean existsByMobileNumber(String mobile);

    boolean existsByEmailAndServiceName(String email, String serviceName);

    boolean existsByMobileNumberAndServiceName(String mobile, String serviceName);

    List<ServiceEnrollment>findByServiceEnrollmentIdIn(List<String> ids);

    List<ServiceEnrollment> findByStatus(EnrollmentStatus status);

    @Query(value = """
        select coalesce(max(cast(substring(service_enrollment_id from 3) as integer)), 0)
        from ecom.service_enrollment
        where service_enrollment_id like 'SE%'
        """, nativeQuery = true)
    Integer findMaxServiceEnrollmentNumber();

    long countByStatusNotIn(java.util.List<EnrollmentStatus> statuses);

    @Query(value = "SELECT status, COUNT(*) FROM ecom.service_enrollment GROUP BY status", nativeQuery = true)
    List<Object[]> countGroupByStatus();

    List<ServiceEnrollment> findTop10ByOrderByCreatedAtDesc();

}
