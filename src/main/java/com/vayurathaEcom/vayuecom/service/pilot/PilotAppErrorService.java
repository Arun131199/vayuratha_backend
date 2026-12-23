package com.vayurathaEcom.vayuecom.service.pilot;

import com.vayurathaEcom.vayuecom.DTO.pilot.PilotAppDtos.*;
import com.vayurathaEcom.vayuecom.enitity.pilot.Pilot;
import com.vayurathaEcom.vayuecom.enitity.pilot.PilotAppError;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotAppErrorRepository;
import com.vayurathaEcom.vayuecom.repository.pilot.PilotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** Crashes sent by the pilot app. */
@Service
@RequiredArgsConstructor
public class PilotAppErrorService {

    private static final int MAX_PER_DAY = 20;
    private static final int KEEP_DAYS = 90;

    private final PilotAppErrorRepository errorRepository;
    private final PilotRepository pilotRepository;

    @Transactional
    public void report(Long pilotId, AppErrorRequest req) {
        if (!pilotRepository.existsById(pilotId)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Partner account not found");
        }
        if (req.message() == null || req.message().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "message is needed");
        }
        LocalDateTime now = LocalDateTime.now();
        // One phone that keeps crashing must not fill the table
        if (errorRepository.countByPilotIdAndCreatedAtAfter(pilotId, now.minusDays(1)) >= MAX_PER_DAY) return;
        errorRepository.deleteOlderThan(now.minusDays(KEEP_DAYS));
        errorRepository.save(PilotAppError.builder().pilotId(pilotId).message(cut(req.message(), 500)).stack(cut(req.stack(), 4000))
                .screen(cut(req.screen(), 200)).appVersion(cut(req.appVersion(), 40)).device(cut(req.device(), 120)).fatal(Boolean.TRUE.equals(req.fatal())).build());
    }

    /** The same problem on many phones is one line. Newest first. */
    @Transactional(readOnly = true)
    public List<AppErrorGroup> groups() {
        Map<String, List<PilotAppError>> byProblem = errorRepository.findTop500ByOrderByIdDesc().stream()
                .collect(Collectors.groupingBy(e -> e.getMessage() + "|" + e.getScreen(), LinkedHashMap::new, Collectors.toList()));
        Set<Long> ids = byProblem.values().stream().flatMap(List::stream).map(PilotAppError::getPilotId).collect(Collectors.toSet());
        Map<Long, String> names = pilotRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Pilot::getId, p -> p.getFullName() == null ? "Pilot #" + p.getId() : p.getFullName()));
        return byProblem.values().stream().map(list -> {
            PilotAppError last = list.getFirst();
            return new AppErrorGroup(last.getId(), last.getMessage(), last.getStack(), last.getScreen(), last.isFatal(), list.size(),
                    list.stream().map(e -> names.get(e.getPilotId())).filter(Objects::nonNull).distinct().limit(10).toList(),
                    list.stream().map(PilotAppError::getAppVersion).filter(Objects::nonNull).distinct().limit(5).toList(),
                    list.stream().map(PilotAppError::getDevice).filter(Objects::nonNull).distinct().limit(5).toList(),
                    last.getCreatedAt());
        }).toList();
    }

    private static String cut(String s, int max) {
        if (s == null) return null;
        String clean = s.replace("\u0000", "").trim(); // Postgres refuses this character
        return clean.length() <= max ? clean : clean.substring(0, max);
    }
}
