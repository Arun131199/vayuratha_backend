package com.vayurathaEcom.vayuecom.repository.events;

import com.vayurathaEcom.vayuecom.enitity.events.EventShow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EventShowRepository extends JpaRepository<EventShow,Long> {
    List<EventShow> findByStatusAndActiveTrueOrderByIdDesc(String status);
    long countByStatusAndActiveTrue(String status);
    List<EventShow> findAllByOrderByIdDesc();
}
