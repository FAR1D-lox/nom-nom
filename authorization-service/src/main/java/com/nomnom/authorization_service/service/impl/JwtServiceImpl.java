package com.nomnom.authorization_service.service.impl;

import io.jsonwebtoken.JwtException;
import org.springframework.security.authentication.BadCredentialsException;
import com.nomnom.authorization_service.service.JwtService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;

@Service
public class JwtServiceImpl implements JwtService {

    @Value("${jwt.secret}")
    private String secretKey;

    @Value("${jwt.expiration}")
    private long expiration;

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(secretKey.getBytes());
    }

    @Override
    public String generateToken(Long userId, String role) {
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(getSigningKey())
                .compact();
    }

    public Long requireUserId(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new BadCredentialsException("Bearer token is required");
        }
        try {
            String subject = Jwts.parser().verifyWith(getSigningKey()).build()
                    .parseSignedClaims(authorization.substring("Bearer ".length())).getPayload().getSubject();
            return Long.parseLong(subject);
        } catch (JwtException | IllegalArgumentException exception) {
            throw new BadCredentialsException("Invalid bearer token", exception);
        }
    }
}
