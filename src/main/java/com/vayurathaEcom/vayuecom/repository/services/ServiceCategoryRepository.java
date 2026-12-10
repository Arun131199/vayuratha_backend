package com.vayurathaEcom.vayuecom.repository.services;

import com.vayurathaEcom.vayuecom.enitity.services.ServiceCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ServiceCategoryRepository extends JpaRepository<ServiceCategory,Long> {
    boolean existsByNameIgnoreCase(String name);
    Optional<ServiceCategory> findByNameIgnoreCase(String name);
    List<ServiceCategory> findByActiveTrueOrderByNameAsc();
    List<ServiceCategory> findAllByOrderByCreatedAtDesc();
}
