package com.nomnom.gateway_service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.http.HttpHeaders;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;

import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class JwtAuthGatewayFilter implements GlobalFilter, Ordered {

    private final GatewayJwtService jwtService;
    private final WebClient authClient = WebClient.create();

    @Value("${AUTH_SERVICE_URL:http://localhost:8080}")
    private String authServiceUrl;

    private static final List<String> AUTH = List.of(
            "/auth/register", "/auth/login", "/auth/recovery/code", "/auth/recovery/confirm",
            "/auth/recovery/password/code", "/auth/recovery/password/confirm"
    );

    private static final List<String> PUBLIC = List.of(
            "/users", "/recipes", "/search", "/ingredients",
            "/comments", "/proposals", "/notifications", "/complaints",
            "/favorites", "/reactions", "/recommendations", "/view-history"
    );

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();

        // 1) публичные отправляем в auth сервис
        if (AUTH.contains(path)) {
            log.info("Navigate to authentication service");
            return chain.filter(exchange);
        }

        String auth = exchange.getRequest().getHeaders().getFirst("Authorization");

        // 2) нет токена - либо гость, либо 401
        if (auth == null || !auth.startsWith("Bearer ")) {
            if (PUBLIC.stream().anyMatch(path::startsWith)) {
                log.info("Navigate to opened service");
                return chain.filter(withHeaders(exchange, null, ""));
            }
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            log.error("Trying to navigate to closed service without authorization");
            return exchange.getResponse().setComplete();
        }

        // 3) есть токен - проверка
        String token = auth.substring(7);
        if (!jwtService.isValid(token)) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            log.error("Invalid jwt token");
            return exchange.getResponse().setComplete();
        }

        String userId = jwtService.extractUserId(token);
        return authClient.get().uri(authServiceUrl + "/auth/session/role")
                .header(HttpHeaders.AUTHORIZATION, auth)
                .retrieve().bodyToMono(String.class)
                .timeout(Duration.ofSeconds(3))
                .onErrorResume(WebClientResponseException.class, exception ->
                        reject(exchange, exception.getStatusCode().is4xxClientError()
                                ? HttpStatus.UNAUTHORIZED : HttpStatus.SERVICE_UNAVAILABLE).then(Mono.empty()))
                .onErrorResume(exception -> reject(exchange, HttpStatus.SERVICE_UNAVAILABLE).then(Mono.empty()))
                .flatMap(role -> "REMOVED".equals(role)
                        ? reject(exchange, HttpStatus.FORBIDDEN)
                        : chain.filter(withHeaders(exchange, userId, role)));
    }

    private ServerWebExchange withHeaders(
            ServerWebExchange ex,
            String userId,
            String role)
    {
        ServerHttpRequest req = ex.getRequest().mutate()
                .headers(h -> {
                    h.remove("X-User-Id");
                    h.remove("X-User-Role");
                })
                .header("X-User-Role", role)
                .header("X-User-Id", userId != null ? userId : "")
                .build();
        return ex.mutate().request(req).build();
    }

    @Override
    public int getOrder() {
        return -1;
    }

    private Mono<Void> reject(ServerWebExchange exchange, HttpStatus status) {
        exchange.getResponse().setStatusCode(status);
        return exchange.getResponse().setComplete();
    }
}
