package com.vayurathaEcom.vayuecom.security;

import com.vayurathaEcom.vayuecom.enitity.CompanyUser;
import com.vayurathaEcom.vayuecom.repository.CompanyUserRepository;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtUtils jwtUtils;
    private final CompanyUserRepository companyUserRepository;
    private final UserRepository userRepository;

    public JwtAuthenticationFilter(JwtUtils jwtUtils, CompanyUserRepository companyUserRepository,
                                   UserRepository userRepository) {
        this.jwtUtils = jwtUtils;
        this.companyUserRepository = companyUserRepository;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(@NotNull HttpServletRequest request,
                                    @NotNull HttpServletResponse response,
                                    @NotNull FilterChain filterChain) throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);
        if (jwtUtils.isTokenValid(token) && SecurityContextHolder.getContext().getAuthentication() == null) {
            String email = jwtUtils.extractEmail(token);
            String userType = jwtUtils.extractUserType(token);

            List<GrantedAuthority> authorities = new ArrayList<>();
            if ("COMPANY_USER".equals(userType)) {
                String role = jwtUtils.extractRole(token);
                Set<String> permissions = jwtUtils.extractPermissions(token);
                // deactivated / archived / deleted staff lose access at once, not when the token expires
                if (!isActiveStaff(email)) {
                    filterChain.doFilter(request, response);
                    return;
                }
                authorities.add(new SimpleGrantedAuthority(UserTypes.COMPANY));
                if (role != null) {
                    authorities.add(new SimpleGrantedAuthority("ROLE_" + role));
                    String normalized = "ROLE_" + role.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
                    if (!normalized.equals("ROLE_" + role)) authorities.add(new SimpleGrantedAuthority(normalized));
                }
                permissions.forEach(p -> authorities.add(new SimpleGrantedAuthority("PERMISSION_" + p)));
            } else if ("PILOT".equals(userType)) {
                authorities.add(new SimpleGrantedAuthority(UserTypes.PILOT));
                authorities.add(new SimpleGrantedAuthority("ROLE_PILOT"));
            } else if ("MOBILE_USER".equals(userType)) {
                // a deleted or blocked customer loses access at once, not when the token expires
                if (!isActiveCustomer(jwtUtils.extractUserId(token), email)) {
                    filterChain.doFilter(request, response);
                    return;
                }
                authorities.add(new SimpleGrantedAuthority(UserTypes.MOBILE));
            }

            UsernamePasswordAuthenticationToken authenticationToken =
                    new UsernamePasswordAuthenticationToken(email, null, authorities);
            authenticationToken.setDetails(new TokenDetails(jwtUtils.extractUserId(token), userType));
            SecurityContextHolder.getContext().setAuthentication(authenticationToken);
        }

        filterChain.doFilter(request, response);
    }

    /**
     * The email must match too: a login from another server (local / live) has the same key but its id belongs to
     * someone else here. After an email change the customer's other phones just refresh their token.
     */
    private boolean isActiveCustomer(Long userId, String email) {
        return userId != null && email != null && userRepository.findById(userId)
                .map(user -> !Boolean.FALSE.equals(user.getActive()) && email.equalsIgnoreCase(user.getEmail()))
                .orElse(false);
    }

    private boolean isActiveStaff(String email) {
        CompanyUser user = email == null ? null : companyUserRepository.findByEmail(email).orElse(null);
        return user != null && !Boolean.FALSE.equals(user.getActive()) && !Boolean.TRUE.equals(user.getArchived());
    }
}
