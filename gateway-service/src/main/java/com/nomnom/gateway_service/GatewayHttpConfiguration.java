package com.nomnom.gateway_service;

import java.time.Duration;
import org.springframework.cloud.gateway.config.HttpClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

@Configuration
class GatewayHttpConfiguration {

    @Bean
    HttpClientCustomizer gatewayDnsRefresh() {
        return this::withServiceDiscovery;
    }

    @Bean
    WebClient authClient() {
        return WebClient.builder()
                .clientConnector(new ReactorClientHttpConnector(withServiceDiscovery(HttpClient.create())))
                .build();
    }

    private HttpClient withServiceDiscovery(HttpClient client) {
        // A recreated Compose service can receive a new IP under the same name.
        return client.resolver(spec -> spec.cacheMaxTimeToLive(Duration.ofSeconds(5)));
    }
}
