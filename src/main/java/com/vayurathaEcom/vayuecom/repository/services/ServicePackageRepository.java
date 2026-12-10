package com.vayurathaEcom.vayuecom.repository.services;

import com.vayurathaEcom.vayuecom.enitity.services.ServicePackage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ServicePackageRepository extends JpaRepository<ServicePackage,Long> {
    List<ServicePackage> findByService_IdAndActiveTrueOrderByDisplayOrderAscIdAsc(Long serviceId);
    List<ServicePackage> findByService_IdOrderByDisplayOrderAscIdAsc(Long serviceId);
}
