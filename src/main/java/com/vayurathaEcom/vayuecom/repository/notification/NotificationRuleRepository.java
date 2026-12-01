package com.vayurathaEcom.vayuecom.repository.notification;

import com.vayurathaEcom.vayuecom.enitity.NotificationRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationRuleRepository extends JpaRepository<NotificationRule, Long> {
    Optional<NotificationRule> findBySegment(String segment);
    List<NotificationRule> findByEnabledTrue();
}