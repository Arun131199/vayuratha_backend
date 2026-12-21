package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.enitity.RpcBatchSlot;
import com.vayurathaEcom.vayuecom.enums.BatchDay;
import com.vayurathaEcom.vayuecom.enums.SlotStatus;
import com.vayurathaEcom.vayuecom.repository.RpcBatchSlotRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;

@Service
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "rpc.slots.auto-generate", havingValue = "true")
public class RpcSlotScheduler {

    private final RpcBatchSlotRepository slotRepository;
    private final com.vayurathaEcom.vayuecom.service.rpto.RptoService rptoService;

    @Scheduled(cron = "0 0 1 * * *")
    public void generateRpcSlots() {
        var rpto = rptoService.resolve(null);
        LocalDate today = LocalDate.now();
        LocalDate endDate = today.plusMonths(3);
        LocalDate date = today;
        while (!date.isAfter(endDate)) {
            DayOfWeek day = date.getDayOfWeek();
            BatchDay batchDay = null;
            if (day == DayOfWeek.MONDAY) {
                batchDay = BatchDay.MONDAY;
            } else if (day == DayOfWeek.THURSDAY) {
                batchDay = BatchDay.THURSDAY;
            }

            if (batchDay != null) {
                boolean exists = slotRepository.existsByRpto_IdAndBatchDate(rpto.getId(), date);
                if (!exists) {
                    RpcBatchSlot slot = RpcBatchSlot.builder()
                            .rpto(rpto)
                            .batchDate(date)
                            .batchDay(batchDay)
                            .maxStudents(5)
                            .bookedStudents(0)
                            .status(SlotStatus.AVAILABLE)
                            .build();
                    slotRepository.save(slot);
                    log.info("RPC slot created: {} {}", date, batchDay);
                }
            }
            date = date.plusDays(1);
        }
    }
}