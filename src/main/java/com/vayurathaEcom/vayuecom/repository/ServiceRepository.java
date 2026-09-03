package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.ServiceEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface ServiceRepository extends JpaRepository<ServiceEntity,Long> , JpaSpecificationExecutor<ServiceEntity> {
    Optional<ServiceEntity> findByServiceId(String serviceId);
    boolean existsByServiceName(String serviceName);
    List<ServiceEntity> findByServiceIdIn(List<String> serviceIds);

    Page<ServiceEntity> findAll(Specification<ServiceEntity> search, Pageable pageable);

    long countByActiveTrue();
    long countByCategoryIsNotNull();

    List<ServiceEntity> findByActiveTrue();
    List<ServiceEntity> findByActiveFalse();
}
