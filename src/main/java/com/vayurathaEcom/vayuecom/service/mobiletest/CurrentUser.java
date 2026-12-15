package com.vayurathaEcom.vayuecom.service.mobiletest;

import com.vayurathaEcom.vayuecom.security.JwtUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

@Component
@RequiredArgsConstructor
public class CurrentUser {

    private static final String MOBILE_USER = "MOBILE_USER";

    private final JwtUtils jwtUtils;

    public Long id() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            throw unauthorized();
        }
        HttpServletRequest request = attributes.getRequest();
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw unauthorized();
        }

        String token = header.substring(7).trim();
        try {
            if (!jwtUtils.isTokenValid(token)) {
                throw unauthorized();
            }
            if (!MOBILE_USER.equals(jwtUtils.extractUserType(token))) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Please log in with your customer account to continue");
            }
            Long userId = jwtUtils.extractUserId(token);
            if (userId == null) {
                throw unauthorized();
            }
            return userId;
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            throw unauthorized();
        }
    }

    private ResponseStatusException unauthorized() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in to continue");
    }
}