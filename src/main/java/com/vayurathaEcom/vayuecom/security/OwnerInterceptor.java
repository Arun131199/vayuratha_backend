package com.vayurathaEcom.vayuecom.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Map;

/**
 * Every endpoint that takes a userId in the URL (/…/{userId} or ?userId=) is only for that user
 * (or dashboard staff). Guests may still send ?userId= on the public product/course lists.
 */
@Component
@RequiredArgsConstructor
public class OwnerInterceptor implements HandlerInterceptor {

    private final AccessGuard guard;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Object vars = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        if (vars instanceof Map<?, ?> map && map.get("userId") instanceof String pathUserId) {
            // staff may look at a customer's data, but only the customer may change it
            if ("GET".equalsIgnoreCase(request.getMethod())) {
                guard.requireSelfOrStaff(parse(pathUserId));
            } else {
                guard.requireSelf(parse(pathUserId));
            }
        }
        String param = request.getParameter("userId");
        if (param != null && !param.isBlank() && guard.isMobileUser()) {
            guard.requireSelfOrStaff(parse(param));
        }
        return true;
    }

    private static Long parse(String value) {
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "User details are not valid. Please log in again");
        }
    }
}
