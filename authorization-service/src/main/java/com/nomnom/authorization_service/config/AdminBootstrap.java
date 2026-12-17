package com.nomnom.authorization_service.config;

import com.nomnom.authorization_service.dto.RegisterRequest;
import com.nomnom.authorization_service.service.impl.AuthorizationServiceImpl;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private final AuthorizationServiceImpl service;
    private final Environment environment;
    private final Validator validator;

    @Override
    public void run(ApplicationArguments args) {
        String username = environment.getProperty("BOOTSTRAP_ADMIN_USERNAME");
        String mail = environment.getProperty("BOOTSTRAP_ADMIN_MAIL");
        String password = environment.getProperty("BOOTSTRAP_ADMIN_PASSWORD");
        if (!StringUtils.hasText(username) && !StringUtils.hasText(mail) && !StringUtils.hasText(password)) {
            return;
        }

        RegisterRequest request = new RegisterRequest(username, mail, password, null);
        if (!validator.validate(request).isEmpty()) {
            throw new IllegalStateException("Set a valid bootstrap administrator username, email and password");
        }
        service.bootstrapAdmin(request);
    }
}
