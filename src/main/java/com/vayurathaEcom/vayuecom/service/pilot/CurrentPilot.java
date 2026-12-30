package com.vayurathaEcom.vayuecom.service.pilot;

import com.vayurathaEcom.vayuecom.security.JwtUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
@RequiredArgsConstructor
public class CurrentPilot {

    private final JwtUtils jwtUtils;
    private final com.vayurathaEcom.vayuecom.repository.pilot.PilotRepository pilotRepository;

    public Long id(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in");
        }
        String token = header.substring(7).trim();
        if (!jwtUtils.isTokenValid(token)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session expired. Please sign in again");
        }
        if (!"PILOT".equals(jwtUtils.extractUserType(token))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Partner account required");
        }
        Long id = jwtUtils.extractUserId(token);
        if (id == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in");
        // Signed out on every phone from the moment the pilot asks to delete the account
        if (pilotRepository.existsByIdAndDeletionRequestedAtIsNotNull(id)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "This account is waiting to be deleted. Sign in with an OTP to keep it");
        }
        return id;
    }
}
