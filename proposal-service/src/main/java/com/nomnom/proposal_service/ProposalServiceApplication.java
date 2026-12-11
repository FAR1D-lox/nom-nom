package com.nomnom.proposal_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

@SpringBootApplication(exclude = {UserDetailsServiceAutoConfiguration.class})
public class ProposalServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(ProposalServiceApplication.class, args);
	}

}
