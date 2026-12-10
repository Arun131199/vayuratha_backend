package com.vayurathaEcom.vayuecom.service.course;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class CourseSlotHoldScheduler {

    private final CourseBatchService courseBatchService;

    @Scheduled(fixedDelay = 60000, initialDelay = 60000)
    public void releaseExpiredHolds() {
        List<Long> ids = courseBatchService.findExpiredHoldIds();
        if (ids.isEmpty()) {
            return;
        }

        int released = 0;
        for (Long id : ids) {
            try {
                if (courseBatchService.releaseExpiredHold(id)) {
                    released++;
                }
            } catch (Exception e) {
                log.error("Unable to release course seat hold for enrollment row {}", id, e);
            }
        }

        if (released > 0) {
            log.info("Released {} expired course seat hold(s)", released);
        }
    }
}