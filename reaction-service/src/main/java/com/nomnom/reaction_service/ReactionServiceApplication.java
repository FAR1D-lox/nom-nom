package com.nomnom.reaction_service;

import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@EnableScheduling
@SpringBootApplication(exclude = {UserDetailsServiceAutoConfiguration.class})
public class ReactionServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(ReactionServiceApplication.class, args);
	}

}
