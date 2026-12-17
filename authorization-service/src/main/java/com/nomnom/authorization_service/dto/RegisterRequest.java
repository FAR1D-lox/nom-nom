package com.nomnom.authorization_service.dto;

import com.nomnom.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record RegisterRequest(
        @NotBlank String username,
        @NotBlank @Email String mail,
        @NotBlank String password,
        UserRole role
) {
}
