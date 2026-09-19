package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.RpcEnroll;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RpcRepository extends JpaRepository<RpcEnroll,Long>, JpaSpecificationExecutor<RpcEnroll> {
    Optional<RpcEnroll> findByEmail(String email);
    Optional<RpcEnroll> findByEnrollmentId(String enrollmentId);
    Optional<RpcEnroll> findByMobile(String mobile);
    boolean existsByEmail(String email);
    boolean existsByMobile(String mobile);
    List<RpcEnroll> findTop10ByOrderByCreatedAtDesc();
    List<RpcEnroll> findByEnrollmentIdIn(List<String>  enrollmentIds);
}
