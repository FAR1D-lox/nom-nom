package com.nomnom.comment_service.mapper;

import jakarta.validation.constraints.NotBlank;

public record RequestEditCommentDto(
        @NotBlank String message
) {
}
