package com.nomnom.comment_service.service;

import com.nomnom.ReactionChangedEvent;
import com.nomnom.comment_service.mapper.RequestAddCommentDto;
import com.nomnom.comment_service.mapper.RequestEditCommentDto;
import com.nomnom.comment_service.mapper.ResponseCommentDto;

import java.util.List;

public interface CommentService {
    List<ResponseCommentDto> getParentCommentsByRecipe(
            Long recipeId,
            Long cursor,
            int size
    );

    List<ResponseCommentDto> getChildCommentsByRecipeAndParent(
            Long recipeId,
            Long parentId,
            Long cursor,
            int size
    );

    ResponseCommentDto addComment(
            Long userId,
            Long recipeId,
            RequestAddCommentDto addDto
    );

    ResponseCommentDto editComment(
            Long userId,
            Long recipeId,
            Long commentId,
            RequestEditCommentDto editDto
    );

    void removeComment(
            Long userId,
            Long recipeId,
            Long commentId
    ); //должен удалять всех потомков дополнительно

    void updateCommentReactions(ReactionChangedEvent event);

    void removeCommentsByRecipe(Long recipeId);

    void removeCommentsByUser(Long userId);

    void restoreCommentsByUser(Long userId);

    void restoreCommentsByRecipe(Long recipeId);
}
