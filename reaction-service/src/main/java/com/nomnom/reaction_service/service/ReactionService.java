package com.nomnom.reaction_service.service;

import com.nomnom.reaction_service.enums.ReactedType;
import com.nomnom.reaction_service.mapper.RequestReactionDto;
import com.nomnom.reaction_service.mapper.ResponseReactionsDto;
import com.nomnom.reaction_service.mapper.ResponseUserReactionDto;

import java.util.List;

public interface ReactionService {

    ResponseReactionsDto getReactions(
            Long reactedId,
            ReactedType type);

    ResponseUserReactionDto getUserReaction(
            Long myId,
            Long reactedId,
            ReactedType type);

    Long addReaction(
            Long myId,
            Long reactedId,
            ReactedType type,
            RequestReactionDto requestDto);

    Long removeReaction(
            Long myId,
            Long reactedId,
            ReactedType type);

    Long removeRecipeTarget(
            Long recipeId
    );

    void removeCommentTargets(Long recipeId, List<Long> commentIds);

    void removeReactionsByUser(Long userId);

    void addRecipeTarget(Long recipeId);

    void setRecipeBanned(Long recipeId, boolean banned);

    void addCommentTarget(Long commentId, Long recipeId);
}
