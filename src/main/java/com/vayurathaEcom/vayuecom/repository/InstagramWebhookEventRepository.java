package com.vayurathaEcom.vayuecom.repository;

import java.util.Collection;
import java.util.List;

import com.vayurathaEcom.vayuecom.enitity.InstagramWebhookEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InstagramWebhookEventRepository extends JpaRepository<InstagramWebhookEvent, Long> {

    List<InstagramWebhookEvent> findTop50ByStatusInAndAttemptsLessThanOrderByReceivedAtAsc(
            Collection<InstagramWebhookEvent.Status> statuses, int maxAttempts);
}
