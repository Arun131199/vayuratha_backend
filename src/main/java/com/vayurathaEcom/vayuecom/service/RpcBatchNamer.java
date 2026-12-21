package com.vayurathaEcom.vayuecom.service;

import com.vayurathaEcom.vayuecom.enitity.RpcBatchSlot;
import com.vayurathaEcom.vayuecom.repository.RpcBatchSlotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Slf4j
@Component
@RequiredArgsConstructor
public class RpcBatchNamer {

    private final RpcBatchSlotRepository slotRepository;

    public Map<Long, String> namesFor(Collection<RpcBatchSlot> slots) {
        Set<YearMonth> months = new LinkedHashSet<>();
        for (RpcBatchSlot slot : slots) {
            months.add(YearMonth.from(slot.getBatchDate()));
        }

        Map<Long, String> names = new HashMap<>();
        for (YearMonth month : months) {
            List<RpcBatchSlot> inMonth = slotRepository.findByBatchDateBetweenOrderByBatchDateAsc(
                    month.atDay(1),
                    month.atEndOfMonth()
            );

            String label = month.getMonth().getDisplayName(TextStyle.NARROW_STANDALONE, Locale.ENGLISH);

            // Each RPTO numbers its own batches
            Map<Long, Integer> numbers = new HashMap<>();
            for (RpcBatchSlot slot : inMonth) {
                Long rptoId = slot.getRpto() != null ? slot.getRpto().getId() : 0L;
                names.put(slot.getId(), label + numbers.merge(rptoId, 1, Integer::sum));
            }
        }
        return names;
    }

    public String nameFor(RpcBatchSlot slot) {
        String name = namesFor(List.of(slot)).get(slot.getId());
        if (name != null) {
            return name;
        }
        String label = YearMonth.from(slot.getBatchDate()).getMonth()
                .getDisplayName(TextStyle.NARROW_STANDALONE, Locale.ENGLISH);
        return label + slot.getBatchDate().getDayOfMonth();
    }
}
