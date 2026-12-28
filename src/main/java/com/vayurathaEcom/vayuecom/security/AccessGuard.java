package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enitity.Order;
import com.vayurathaEcom.vayuecom.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * "Is this record yours?" checks. URL rules in SecurityConfig only say who may call an endpoint;
 * these make sure a customer can only reach their own data. Dashboard staff are not restricted here.
 */
@Component
@RequiredArgsConstructor
public class AccessGuard {

    private final OrderRepository orderRepository;

    private static Authentication auth() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    private static boolean has(String authority) {
        Authentication auth = auth();
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> authority.equals(a.getAuthority()));
    }

    public boolean isStaff() {
        return has(UserTypes.COMPANY);
    }

    public boolean isMobileUser() {
        return has(UserTypes.MOBILE);
    }

    /** Id of the logged-in customer, or null for staff, pilots and guests. */
    public Long mobileUserId() {
        Authentication auth = auth();
        return isMobileUser() && auth.getDetails() instanceof TokenDetails details ? details.userId() : null;
    }

    /** Login email of the customer. */
    public String mobileEmail() {
        return isMobileUser() ? auth().getName() : null;
    }

    public Long requireMobileUserId() {
        Long id = mobileUserId();
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Please log in with your customer account to continue");
        }
        return id;
    }

    /** Staff with one of these permissions, or a full admin role. */
    public boolean can(String... permissions) {
        if (has("ROLE_ADMIN") || has("ROLE_SUPER_ADMIN")) return true;
        for (String p : permissions) {
            if (has("PERMISSION_" + p)) return true;
        }
        return false;
    }

    public void requirePermission(String... permissions) {
        if (can(permissions)) return;
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have permission to do this. Please contact your admin");
    }

    /** Only the customer themselves: used for changes to a customer's own cart, wishlist and addresses. */
    public void requireSelf(Long userId) {
        if (userId == null || !userId.equals(mobileUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only change your own account details");
        }
    }

    public void requireSelfOrStaff(Long userId) {
        if (isStaff()) return;
        if (userId == null || !userId.equals(mobileUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only access your own account details");
        }
    }

    public void requireOrderAccess(Long orderId) {
        checkOrder(orderRepository.findById(orderId).orElse(null));
    }

    public void requireOrderAccess(String orderId) {
        checkOrder(orderRepository.findByOrderId(orderId).orElse(null));
    }

    private void checkOrder(Order order) {
        if (order == null) throw orderNotFound();
        if (isStaff()) return;
        // "not found" on purpose: do not reveal that the order exists
        if (order.getUserId() == null || !order.getUserId().equals(mobileUserId())) throw orderNotFound();
    }

    private static ResponseStatusException orderNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found");
    }
}
