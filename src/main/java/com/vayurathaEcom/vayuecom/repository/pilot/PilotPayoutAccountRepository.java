package com.vayurathaEcom.vayuecom.repository.pilot;

import com.vayurathaEcom.vayuecom.enitity.pilot.PilotPayoutAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PilotPayoutAccountRepository extends JpaRepository<PilotPayoutAccount, Long> {
    Optional<PilotPayoutAccount> findByPilotId(Long pilotId);
    List<PilotPayoutAccount> findByPilotIdIn(Collection<Long> pilotIds);
    List<PilotPayoutAccount> findByStatusOrderBySubmittedAtAsc(PilotPayoutAccount.Status status);
}