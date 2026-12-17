package com.nomnom.authorization_service.service.impl;

import io.jsonwebtoken.JwtException;
import org.springframework.security.authentication.BadCredentialsException;
import com.nomnom.authorization_service.service.JwtService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Service
public class JwtServiceImpl implements JwtService {

    private final SecretKey signingKey;
    private final long expiration;

    public JwtServiceImpl(@Value("${jwt.secret}") String secret, @Value("${jwt.expiration}") long expiration) {
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expiration = expiration;
    }

    @Override
    public String generateToken(Long userId, String role) {
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(signingKey)
                .compact();
    }

    public Long requireUserId(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new BadCredentialsException("Bearer token is required");
        }
        try {
            String subject = Jwts.parser().verifyWith(signingKey).build()
                    .parseSignedClaims(authorization.substring("Bearer ".length())).getPayload().getSubject();
            return Long.parseLong(subject);
        } catch (JwtException | IllegalArgumentException exception) {
            throw new BadCredentialsException("Invalid bearer token", exception);
        }
    }
}
