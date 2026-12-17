package com.nomnom.authorization_service.config;

import com.nomnom.UserRole;
import com.nomnom.authorization_service.entity.AuthorizationEntity;
import com.nomnom.authorization_service.repository.AuthorizationRepository;
import com.nomnom.authorization_service.service.impl.JwtServiceImpl;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtServiceImpl jwtService;
    private final AuthorizationRepository repository;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            authenticate(authorization);
        }
        filterChain.doFilter(request, response);
    }

    private void authenticate(String authorization) {
        Long userId;
        try {
            userId = jwtService.requireUserId(authorization);
        } catch (BadCredentialsException exception) {
            return;
        }

        AuthorizationEntity account = repository.findById(userId).orElse(null);
        if (account == null) {
            return;
        }
        UserRole role = account.isBanned() ? UserRole.BANNED : account.getRole();
        UserDetails userDetails = User.withUsername(userId.toString()).password("").roles(role.name()).build();
        UsernamePasswordAuthenticationToken authentication = UsernamePasswordAuthenticationToken.authenticated(
                userDetails, null, userDetails.getAuthorities());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
    }
}
