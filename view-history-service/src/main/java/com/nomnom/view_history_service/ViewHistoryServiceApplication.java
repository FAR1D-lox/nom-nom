package com.nomnom.view_history_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

@SpringBootApplication(exclude = {UserDetailsServiceAutoConfiguration.class})
public class ViewHistoryServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(ViewHistoryServiceApplication.class, args);
	}

}
