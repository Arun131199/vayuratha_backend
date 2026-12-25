package com.vayurathaEcom.vayuecom.security.integrity;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/** Runs the Play Integrity check on the paths listed in WebMvcSecurityConfig. */
@Component
@RequiredArgsConstructor
public class PlayIntegrityInterceptor implements HandlerInterceptor {

    private final PlayIntegrityService integrity;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("POST".equals(request.getMethod())) integrity.check(request);
        return true;
    }
}
