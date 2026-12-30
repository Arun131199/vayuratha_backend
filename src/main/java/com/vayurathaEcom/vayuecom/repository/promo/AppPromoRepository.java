package com.vayurathaEcom.vayuecom.repository.promo;

import com.vayurathaEcom.vayuecom.enitity.promo.AppPromo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface AppPromoRepository extends JpaRepository<AppPromo, Long> {

    List<AppPromo> findAllByOrderByIdDesc();

    @Query("select p from AppPromo p where p.active = true and p.startDate <= :day and p.endDate >= :day")
    List<AppPromo> running(LocalDate day);
}
