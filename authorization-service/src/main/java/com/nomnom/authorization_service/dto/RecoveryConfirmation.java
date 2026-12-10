package com.nomnom.authorization_service.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record RecoveryConfirmation(
        @NotBlank @Email String mail,
        @Positive Long recipeId,
        @NotBlank @Pattern(regexp = "[0-9]{6}") String code
) {
}
