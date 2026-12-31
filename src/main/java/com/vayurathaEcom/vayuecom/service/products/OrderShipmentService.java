package com.vayurathaEcom.vayuecom.service.products;

import com.vayurathaEcom.vayuecom.enitity.Order;
import com.vayurathaEcom.vayuecom.enitity.OrderTracking;
import com.vayurathaEcom.vayuecom.enums.OrderStatus;
import com.vayurathaEcom.vayuecom.enums.TrackingStatus;
import com.vayurathaEcom.vayuecom.repository.OrderRepository;
import com.vayurathaEcom.vayuecom.repository.OrderTrackingRepository;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import com.vayurathaEcom.vayuecom.service.ExpoPushService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Courier name and tracking ID of a store order, entered by staff and shown to the customer. */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderShipmentService {

    private static final Set<OrderStatus> CLOSED = Set.of(OrderStatus.CANCELLED, OrderStatus.REFUNDED, OrderStatus.RETURNED);

    private final OrderRepository orderRepo;
    private final OrderTrackingRepository trackingRepo;
    private final UserRepository userRepo;
    private final ExpoPushService expoPushService;

    public record ShipmentRequest(String courierName, String trackingNumber, String trackingUrl) {}

    @Transactional
    public void update(Long orderId, ShipmentRequest req) {
        Order order = orderRepo.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (CLOSED.contains(order.getOrderStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This order is " + order.getOrderStatus().name().toLowerCase() + ", so it can't get a tracking ID");
        }
        String courier = clean(req.courierName(), 100, "Courier name");
        String number = clean(req.trackingNumber(), 100, "Tracking ID");
        String url = clean(req.trackingUrl(), 500, "Tracking link");
        if (number == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter the tracking ID");
        }
        if (courier == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter the courier name");
        }
        if (url != null && !url.matches("(?i)^https?://\\S+$")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a full tracking link, starting with https");
        }

        boolean changed = !Objects.equals(number, order.getTrackingNumber()) || !Objects.equals(courier, order.getCourierName());
        order.setCourierName(courier);
        order.setTrackingNumber(number);
        order.setTrackingUrl(url);
        order.setShipmentUpdatedAt(LocalDateTime.now());
        orderRepo.save(order);

        if (changed) {
            trackingRepo.save(OrderTracking.builder()
                    .order(order)
                    .status(TrackingStatus.SHIPPED)
                    .description("Shipped with " + courier + ". Tracking ID: " + number)
                    .location(order.getCity())
                    .build());
            notifyCustomer(order);
        }
    }

    @Transactional
    public void clear(Long orderId) {
        Order order = orderRepo.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        order.setCourierName(null);
        order.setTrackingNumber(null);
        order.setTrackingUrl(null);
        order.setShipmentUpdatedAt(LocalDateTime.now());
        orderRepo.save(order);
    }

    private static String clean(String value, int max, String field) {
        if (value == null || value.isBlank()) return null;
        String v = value.trim();
        if (v.length() > max) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " can be at most " + max + " characters");
        }
        return v;
    }

    private void notifyCustomer(Order order) {
        if (order.getUserId() == null) return;
        try {
            userRepo.findById(order.getUserId()).ifPresent(user -> {
                if (user.getPushToken() != null && !user.getPushToken().isBlank()) {
                    expoPushService.sendPushNotification(user.getPushToken(), "Order Shipped",
                            "Your order " + order.getOrderId() + " is on the way with " + order.getCourierName()
                                    + ". Tracking ID: " + order.getTrackingNumber(),
                            Map.of("orderId", order.getOrderId(), "type", "ORDER_STATUS", "target", "TrackOrders"));
                }
            });
        } catch (Exception e) {
            log.warn("Could not send shipment push for order {}: {}", order.getOrderId(), e.getMessage());
        }
    }
}
