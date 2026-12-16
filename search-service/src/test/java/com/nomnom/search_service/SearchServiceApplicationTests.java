package com.nomnom.search_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "spring.kafka.listener.auto-startup=false")
class SearchServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
