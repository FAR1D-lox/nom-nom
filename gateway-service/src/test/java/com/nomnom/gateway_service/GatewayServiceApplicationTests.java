package com.nomnom.gateway_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "jwt.secret=gateway-test-fixture-only-0000000000")
public class GatewayServiceApplicationTests {

    @Test
    void contextLoads() {
    }

}
