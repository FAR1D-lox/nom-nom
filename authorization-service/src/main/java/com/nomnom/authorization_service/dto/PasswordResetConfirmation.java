package com.nomnom.authorization_service.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record PasswordResetConfirmation(
        @NotBlank @Email String mail,
        @NotBlank String code,
        @NotBlank String newPassword,
        @NotBlank String repeatedPassword
) {
}
