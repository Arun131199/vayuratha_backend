package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.services.ServiceEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ServiceRepository extends JpaRepository<ServiceEntity,Long> , JpaSpecificationExecutor<ServiceEntity> {
    Optional<ServiceEntity> findByServiceId(String serviceId);
    boolean existsByServiceId(String serviceId);
    boolean existsByServiceName(String serviceName);
    List<ServiceEntity> findByServiceIdIn(List<String> serviceIds);

    Page<ServiceEntity> findAll(Specification<ServiceEntity> search, Pageable pageable);

    long countByActiveTrue();
    long countByCategoryIsNotNull();
    List<ServiceEntity> findByServiceNameContainingIgnoreCaseOrAboutServiceContainingIgnoreCase(String name, String desc);
    List<ServiceEntity> findByActiveTrue();
    List<ServiceEntity> findByActiveFalse();

    @Query("SELECT s FROM ServiceEntity s WHERE " +
            "LOWER(s.serviceName) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(s.category) LIKE LOWER(CONCAT('%', :query, '%'))")
    List<ServiceEntity> searchByNameOrCategory(@Param("query") String query);

    List<ServiceEntity> findByServiceCategory_IdAndActiveTrue(Long categoryId);
    long countByServiceCategory_IdAndActiveTrue(Long categoryId);

    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true)
    @org.springframework.data.jpa.repository.Query("UPDATE ServiceEntity s SET s.category = :name WHERE s.serviceCategory.id = :categoryId")
    int renameCategory(@org.springframework.data.repository.query.Param("categoryId") Long categoryId,
                       @org.springframework.data.repository.query.Param("name") String name);
}
