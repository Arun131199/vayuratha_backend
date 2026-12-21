package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.Rpto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RptoRepository extends JpaRepository<Rpto, Long> {
    List<Rpto> findAllByOrderByMainRptoDescNameAsc();
    List<Rpto> findByActiveTrueOrderByNameAsc();
    Optional<Rpto> findFirstByMainRptoTrueOrderByIdAsc();
}
