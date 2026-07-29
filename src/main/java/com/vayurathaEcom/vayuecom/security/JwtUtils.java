package com.vayurathaEcom.vayuecom.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.function.Function;

@Component
public class JwtUtils {
    @Value("${jwt.secret}")
    private String secret;
    @Value("${jwt.expiration-ms}")
    private long expirationMs;

    private SecretKey getSecretKey(){
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
    }

    public String generateToken(String email,Long userId){
        Date now=new Date();
        Date expiry=new Date(now.getTime()+expirationMs);
        io.jsonwebtoken.JwtBuilder builder = Jwts.builder();
        builder.subject(email);
        builder.claim("userId", userId);
        builder.issuedAt(now);
        builder.expiration(expiry);
        builder.signWith(getSecretKey());
        return builder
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
        return extractClaim(token,Claims::getSubject);
    }

    public Long extractUserId(String token){
        return extractAllClaims(token).get("userId",Long.class);
    }

    public boolean isTokenValid(String token) {
        try {
            return !extractAllClaims(token).getExpiration().before(new Date());
        } catch (Exception e) {
            return false;
        }
    }



}
