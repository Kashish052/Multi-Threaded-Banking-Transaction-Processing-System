
package com.kashish.bank.auth.security;

import com.kashish.bank.auth.model.AuthUser;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.Base64;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final long expirationMs;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-ms:3600000}") long expirationMs) {

        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException(
                    "JWT secret must be configured."
            );
        }

        byte[] keyBytes = Decoders.BASE64.decode(secret);

        if (keyBytes.length < 32) {
            throw new IllegalArgumentException(
                    "JWT secret must contain at least 32 bytes."
            );
        }

        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.expirationMs = expirationMs;
    }

    public String generateToken(AuthUser user) {

        Date now = new Date();
        Date expiration = new Date(
                now.getTime() + expirationMs
        );

        return Jwts.builder()
                .subject(String.valueOf(user.userId()))
                .claim("email", user.email())
                .claim("role", user.role())
                .issuedAt(now)
                .expiration(expiration)
                .signWith(signingKey)
                .compact();
    }

    public Long extractUserId(String token) {

        String subject = extractClaims(token).getSubject();

        return Long.parseLong(subject);
    }

    public String extractEmail(String token) {

        return extractClaims(token).get("email", String.class);
    }

    public String extractRole(String token) {

        return extractClaims(token).get("role", String.class);
    }

    public boolean isTokenValid(String token, AuthUser user) {

        try {
            Claims claims = extractClaims(token);

            return claims.getSubject().equals(
                        String.valueOf(user.userId()))
                    && claims.get("email", String.class)
                        .equals(user.email())
                    && claims.get("role", String.class)
                        .equals(user.role())
                    && !user.active() == false
                    && claims.getExpiration().after(new Date());

        } catch (JwtException | IllegalArgumentException
                 | NullPointerException exception) {

            return false;
        }
    }

    public boolean isTokenValid(String token) {

        try {
            extractClaims(token);
            return true;

        } catch (JwtException | IllegalArgumentException
                 | NullPointerException exception) {

            return false;
        }
    }

    private Claims extractClaims(String token) {

        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
