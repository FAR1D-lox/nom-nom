package com.nomnom.authorization_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "jwt.secret=authorization-test-fixture-only-0000")
class AuthorizationServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
