package com.nomnom.comment_service.mapper;

public record RequestAddCommentDto(
        Long parentId,
        String message
) {
}
