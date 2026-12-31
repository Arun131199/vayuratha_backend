package com.vayurathaEcom.vayuecom.service.notification;

import com.vayurathaEcom.vayuecom.DTO.notification.NotificationAutomationDtos.RuleResponse;
import com.vayurathaEcom.vayuecom.DTO.notification.NotificationAutomationDtos.RuleUpdateRequest;
import com.vayurathaEcom.vayuecom.enitity.NotificationRule;
import com.vayurathaEcom.vayuecom.enums.NotificationSegment;
import com.vayurathaEcom.vayuecom.repository.notification.NotificationRuleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class NotificationRuleService {

    private record Defaults(String title, String body, int delay, int repeat, int max, int maxAge) {
    }

    private static final Map<NotificationSegment, Defaults> DEFAULTS = new EnumMap<>(NotificationSegment.class);

    static {
        DEFAULTS.put(NotificationSegment.CART_PRODUCTS, new Defaults(
                "Your cart is waiting 🛒",
                "Hi {name}, the items in your cart are still waiting for you. Complete your order whenever you're ready.",
                2, 24, 3, 168));
        DEFAULTS.put(NotificationSegment.CART_SERVICES, new Defaults(
                "Ready to book your service?",
                "Hi {name}, you added a service to your cart. Book it now and our team will get in touch with you.",
                4, 24, 2, 168));
        DEFAULTS.put(NotificationSegment.WISHLIST_COURSES, new Defaults(
                "Your saved course is waiting 🎓",
                "Hi {name}, the course you saved is open for enrolment. Enrol now and start learning with Vayuratha.",
                24, 72, 2, 336));
        DEFAULTS.put(NotificationSegment.WISHLIST_PRODUCTS, new Defaults(
                "Still interested?",
                "Hi {name}, the product you saved is still available. Take a look and order when you're ready.",
                24, 72, 2, 336));
        DEFAULTS.put(NotificationSegment.WISHLIST_SERVICES, new Defaults(
                "Your saved service",
                "Hi {name}, the service you saved is available for booking. Book your slot today.",
                24, 72, 2, 336));
        DEFAULTS.put(NotificationSegment.PENDING_PAYMENT_COURSES, new Defaults(
                "Complete your enrolment",
                "Hi {name}, your course enrolment is waiting for payment. Complete it to confirm your seat.",
                6, 24, 3, 120));
        DEFAULTS.put(NotificationSegment.BALANCE_DUE_COURSES, new Defaults(
                "Balance payment reminder",
                "Hi {name}, {balance} is still to be paid for {course}. Tap to pay it in My Courses.",
                72, 72, 5, 2160));
        DEFAULTS.put(NotificationSegment.PENDING_PAYMENT_PRODUCTS, new Defaults(
                "Your order is waiting for payment",
                "Hi {name}, your order is awaiting payment. Complete the payment to confirm it.",
                1, 12, 3, 72));
        DEFAULTS.put(NotificationSegment.PENDING_PAYMENT_SERVICES, new Defaults(
                "Confirm your service booking",
                "Hi {name}, your service booking is awaiting payment. Pay now to confirm your slot.",
                6, 24, 3, 120));
    }

    private final NotificationRuleRepository rules;

    /** Creates the default rule rows (all disabled) the first time the app starts. */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seedDefaults() {
        for (NotificationSegment segment : NotificationSegment.values()) {
            if (rules.findBySegment(segment.name()).isPresent()) {
                continue;
            }
            Defaults d = DEFAULTS.get(segment);
            NotificationRule rule = new NotificationRule();
            rule.setSegment(segment.name());
            rule.setEnabled(false);
            rule.setTitle(d.title());
            rule.setBody(d.body());
            rule.setDelayHours(d.delay());
            rule.setRepeatHours(d.repeat());
            rule.setMaxReminders(d.max());
            rule.setMaxAgeHours(d.maxAge());
            rule.setUpdatedAt(LocalDateTime.now());
            rule.setUpdatedBy("system");
            rules.save(rule);
        }
    }

    @Transactional(readOnly = true)
    public List<RuleResponse> list() {
        return rules.findAll().stream()
                .sorted((a, b) -> Integer.compare(
                        NotificationSegment.from(a.getSegment()).ordinal(),
                        NotificationSegment.from(b.getSegment()).ordinal()))
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public RuleResponse update(String segmentRaw, RuleUpdateRequest request, String updatedBy) {
        NotificationSegment segment = NotificationSegment.from(segmentRaw);
        NotificationRule rule = rules.findBySegment(segment.name())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification rule not found"));

        rule.setEnabled(request.enabled());
        rule.setTitle(request.title().trim());
        rule.setBody(request.body().trim());
        rule.setDelayHours(request.delayHours());
        rule.setRepeatHours(request.repeatHours());
        rule.setMaxReminders(request.maxReminders());
        rule.setMaxAgeHours(request.maxAgeHours());
        rule.setUpdatedAt(LocalDateTime.now());
        rule.setUpdatedBy(updatedBy);
        return toResponse(rule);
    }

    private RuleResponse toResponse(NotificationRule r) {
        return new RuleResponse(
                r.getSegment(),
                Boolean.TRUE.equals(r.getEnabled()),
                r.getTitle(),
                r.getBody(),
                r.getDelayHours(),
                r.getRepeatHours(),
                r.getMaxReminders(),
                r.getMaxAgeHours(),
                r.getUpdatedAt(),
                r.getUpdatedBy());
    }
}