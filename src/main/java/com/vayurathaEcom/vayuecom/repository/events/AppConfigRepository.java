package com.vayurathaEcom.vayuecom.repository.events;

import com.vayurathaEcom.vayuecom.enitity.events.AppConfig;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AppConfigRepository extends JpaRepository<AppConfig,Long> {
    Optional<AppConfig> findFirstByOrderByIdAsc();
}
