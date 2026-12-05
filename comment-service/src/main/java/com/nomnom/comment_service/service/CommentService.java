package com.nomnom.comment_service.service;

import com.nomnom.ReactionOperation;
import com.nomnom.comment_service.mapper.RequestAddCommentDto;
import com.nomnom.comment_service.mapper.RequestEditCommentDto;
import com.nomnom.comment_service.mapper.ResponseCommentDto;

import java.util.List;

public interface CommentService {
    List<ResponseCommentDto> getParentCommentsByRecipe(
            Long recipeId,
            int page,
            int size
    );

    List<ResponseCommentDto> getChildCommentsByRecipeAndParent(
            Long recipeId,
            Long parentId,
            int page,
            int size
    );

    ResponseCommentDto addComment(
            Long recipeId,
            RequestAddCommentDto addDto
    );

    ResponseCommentDto editComment(
            Long recipeId,
            Long commentId,
            RequestEditCommentDto editDto
    );

    void removeComment(
            Long recipeId,
            Long commentId
    ); //должен удалять всех потомков дополнительно

    void updateCommentReactions(
            Long recipeId,
            Long commentId,
            ReactionOperation reactionOperation
    );
}
