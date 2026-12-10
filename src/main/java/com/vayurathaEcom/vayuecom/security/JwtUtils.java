package com.vayurathaEcom.vayuecom.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Arrays;
import java.util.Date;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class JwtUtils {
    @Value("${jwt.secret}")
    private String secret;
    @Value("${jwt.expiration-ms}")
    private long expirationMs;

    @Value("${pilot.jwt.expiration-ms:2592000000}")
    private long pilotExpirationMs;

    private SecretKey getSecretKey(){
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
    }

    // mobile-user token
    public String generateToken(String email, Long userId){
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);
        return Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("userType", "MOBILE_USER")
                .issuedAt(now)
                .expiration(expiry)
                .signWith(getSecretKey())
                .compact();
    }

    // company/admin-dashboard token, carries role + permissions
    public String generateCompanyToken(String email, Long userId, String roleName, Set<com.vayurathaEcom.vayuecom.enums.Permission> permissions){
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);
        String permissionsCsv = permissions.stream().map(Enum::name).collect(Collectors.joining(","));

        return Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("userType", "COMPANY_USER")
                .claim("role", roleName)
                .claim("permissions", permissionsCsv)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(getSecretKey())
                .compact();
    }

    private <T> T extractClaim(String token, Function<Claims, T> resolver) {
        return resolver.apply(extractAllClaims(token));
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSecretKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String extractEmail(String token){
        return extractClaim(token, Claims::getSubject);
    }

    public Long extractUserId(String token){
        return extractAllClaims(token).get("userId", Long.class);
    }

    public String extractUserType(String token){
        return extractAllClaims(token).get("userType", String.class);
    }

    public String extractRole(String token){
        return extractAllClaims(token).get("role", String.class);
    }

    public Set<String> extractPermissions(String token){
        String csv = extractAllClaims(token).get("permissions", String.class);
        if (csv == null || csv.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(csv.split(",")).collect(Collectors.toSet());
    }

    public boolean isTokenValid(String token) {
        try {
            return !extractAllClaims(token).getExpiration().before(new Date());
        } catch (Exception e) {
            return false;
        }
    }

    public String generatePilotToken(String mobile, Long pilotId){
        Date now = new Date();
        Date expiry = new Date(now.getTime() + pilotExpirationMs);
        return Jwts.builder()
                .subject(mobile)
                .claim("userId", pilotId)
                .claim("userType", "PILOT")
                .issuedAt(now)
                .expiration(expiry)
                .signWith(getSecretKey())
                .compact();
    }
}