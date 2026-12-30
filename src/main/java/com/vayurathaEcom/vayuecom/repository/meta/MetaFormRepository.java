package com.vayurathaEcom.vayuecom.repository.meta;

import com.vayurathaEcom.vayuecom.enitity.meta.MetaForm;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MetaFormRepository extends JpaRepository<MetaForm, String> {
    List<MetaForm> findAllByOrderByName();
    List<MetaForm> findByEnabledTrue();
}
