package com.vayurathaEcom.vayuecom.service.notification;

import com.vayurathaEcom.vayuecom.DTO.notification.NotificationDtos.HistoryItem;
import com.vayurathaEcom.vayuecom.DTO.notification.NotificationDtos.InboxItem;
import com.vayurathaEcom.vayuecom.DTO.notification.NotificationDtos.AudienceUser;
import com.vayurathaEcom.vayuecom.DTO.notification.NotificationDtos.SendRequest;
import com.vayurathaEcom.vayuecom.enitity.NotificationLog;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enums.NotificationSegment;
import com.vayurathaEcom.vayuecom.repository.notification.NotificationLogRepository;
import com.vayurathaEcom.vayuecom.repository.notification.NotificationUserRepository;
import com.vayurathaEcom.vayuecom.service.mobiletest.UserLookup;
import com.vayurathaEcom.vayuecom.serviceImpl.ExpoPushServiceImpl;
import com.vayurathaEcom.vayuecom.DTO.notification.NotificationDtos.SendResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.stream.Collector;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class NotificationSendService {
    private final NotificationAudienceService audienceService;
    private final NotificationUserRepository users;
    private final NotificationLogRepository logs;
    private final ExpoPushServiceImpl expoPushService;
    private final UserLookup userLookup;

    @Value("${notifications.cooldown-hours:24}")
    private int cooldownHours;

    @Value("${notifications.max-recipients-per-send:1000}")
    private int maxRecipients;

    private final ExecutorService executor = Executors.newFixedThreadPool(4);

    void shutdown(){
        executor.shutdown();
    }

    public SendResult send(SendRequest request,String sentBy){
        NotificationSegment segment=NotificationSegment.from(request.segment());
        int minAge=request.minAgeHours()==null?0:Math.max(0,request.minAgeHours());

        List<AudienceUser> audience=audienceService.audience(segment,minAge);
        Set<Long> selected=(request.userIds()==null||request.userIds().isEmpty()?null :new HashSet<>(request.userIds()));
        List<AudienceUser> targets=audience.stream()
                .filter(a->selected==null||selected.contains(a.userId()))
                .toList();

        if(targets.isEmpty()){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"No users found this segment");
        }
        if(targets.size()>maxRecipients){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Applicable for"+maxRecipients+" users found this segment");
        }

        boolean force=Boolean.TRUE.equals(request.force());
        LocalDateTime cooldownSince=LocalDateTime.now().minusHours(cooldownHours);
        Map<Long, User> userMap = users.findActiveByIds(targets.stream().map(AudienceUser::userId).toList()).stream()
                .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));

        String title = request.title().trim();
        String body = request.body().trim();
        String imageUrl = (request.imageUrl() != null && !request.imageUrl().isBlank())
                ? request.imageUrl().trim()
                : null;
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("type", "ENGAGEMENT");
        data.put("segment", segment.name());
        data.put("target", segment.getTarget());
        if (imageUrl != null) {
            data.put("imageUrl", imageUrl);
        }

        int skippedNoToken = 0;
        int skippedCooldown = 0;
        List<Runnable> jobs = new ArrayList<>();

        for (AudienceUser target : targets) {
            User user = userMap.get(target.userId());
            if (user == null || user.getPushToken() == null || user.getPushToken().isBlank()) {
                skippedNoToken++;
                continue;
            }
            if (!force && target.lastNotifiedAt() != null && target.lastNotifiedAt().isAfter(cooldownSince)) {
                skippedCooldown++;
                continue;
            }

            String firstName = firstName(user.getName());
            String personalTitle = title.replace("{name}", firstName);
            String personalBody = body.replace("{name}", firstName);
            String token = user.getPushToken();

            NotificationLog entry = new NotificationLog();
            entry.setUserId(user.getId());
            entry.setSegment(segment.name());
            entry.setTitle(truncate(personalTitle, 200));
            entry.setBody(truncate(personalBody, 1000));
            entry.setTarget(segment.getTarget());
            entry.setImageUrl(imageUrl != null && imageUrl.length() <= 1000 ? imageUrl : null);
            entry.setSentBy(sentBy);
            logs.save(entry);

            jobs.add(() -> expoPushService.sendPushNotification(token, personalTitle, personalBody,imageUrl ,data));
        }

        dispatchAfterCommit(jobs);
        log.info("Targeted notification queued: segment={}, queued={}, noToken={}, cooldown={}, by={}",
                segment, jobs.size(), skippedNoToken, skippedCooldown, sentBy);

        return new SendResult(targets.size(), jobs.size(), skippedNoToken, skippedCooldown);
    }

    /** What was pushed to this customer in the last 30 days, newest first, for the bell list in the app. */
    @Transactional(readOnly = true)
    public List<InboxItem> inbox(Long userId) {
        return logs.findTop50ByUserIdAndCreatedAtAfterOrderByIdDesc(userId, LocalDateTime.now().minusDays(30)).stream()
                .map(row -> new InboxItem(
                        row.getId(),
                        row.getTitle(),
                        row.getBody(),
                        row.getImageUrl(),
                        row.getTarget() != null ? row.getTarget() : segmentTarget(row.getSegment()),
                        row.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant()))
                .toList();
    }

    private static String segmentTarget(String segment) {
        return Arrays.stream(NotificationSegment.values())
                .filter(s -> s.name().equals(segment))
                .map(NotificationSegment::getTarget)
                .findFirst()
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public List<HistoryItem> history() {
        List<NotificationLog> rows = logs.findAll(PageRequest.of(0, 100, Sort.by(Sort.Direction.DESC, "id")))
                .getContent();
        Map<Long, UserLookup.UserInfo> names = userLookup.findAll(
                rows.stream().map(NotificationLog::getUserId).collect(Collectors.toSet()));

        return rows.stream().map(row -> {
            UserLookup.UserInfo info = names.get(row.getUserId());
            return new HistoryItem(
                    row.getId(),
                    row.getUserId(),
                    info != null ? info.name() : "User #" + row.getUserId(),
                    row.getSegment(),
                    row.getTitle(),
                    row.getBody(),
                    row.getSentBy(),
                    row.getCreatedAt());
        }).toList();
    }

    private void dispatchAfterCommit(List<Runnable> jobs) {
        if (jobs.isEmpty()) {
            return;
        }
        Runnable dispatch = () -> jobs.forEach(executor::submit);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatch.run();
                }
            });
        } else {
            dispatch.run();
        }
    }

    private String firstName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "there";
        }
        return fullName.trim().split("\\s+")[0];
    }

    private String truncate(String value, int max) {
        return value.length() > max ? value.substring(0, max) : value;
    }
}

