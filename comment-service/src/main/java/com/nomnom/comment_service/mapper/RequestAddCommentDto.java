package com.nomnom.comment_service.mapper;

import jakarta.validation.constraints.NotBlank;

public record RequestAddCommentDto(
        Long parentId,
        @NotBlank String message
) {
}
