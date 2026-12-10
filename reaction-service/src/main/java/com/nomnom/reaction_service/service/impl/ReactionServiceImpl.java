package com.nomnom.reaction_service.service.impl;

import com.nomnom.SoftDeleteSettings;
import com.nomnom.reaction_service.enums.ReactedType;
import com.nomnom.reaction_service.enums.ReactionType;
import com.nomnom.reaction_service.mapper.RequestReactionDto;
import com.nomnom.reaction_service.mapper.ResponseReactionsDto;
import com.nomnom.reaction_service.mapper.ResponseUserReactionDto;
import com.nomnom.reaction_service.repository.ExistingCommentRepository;
import com.nomnom.reaction_service.repository.ExistingRecipeRepository;
import com.nomnom.reaction_service.repository.ReactionRepository;
import com.nomnom.reaction_service.service.ReactionService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReactionServiceImpl implements ReactionService {

    private final ReactionRepository reactionRepository;
    private final ExistingCommentRepository existingCommentRepository;
    private final ExistingRecipeRepository existingRecipeRepository;

    @Override
    public ResponseReactionsDto getReactions(Long reactedId, ReactedType type) {
        requireTarget(reactedId, type);
        Long likes = reactionRepository.getReactionsCount(reactedId, type, ReactionType.LIKE);
        Long dislikes = reactionRepository.getReactionsCount(reactedId, type, ReactionType.DISLIKE);
        return new ResponseReactionsDto(likes, dislikes);
    }

    @Override
    public ResponseUserReactionDto getUserReaction(Long myId, Long reactedId, ReactedType type) {
        requireTarget(reactedId, type);
        return null;
    }

    @Override
    public Long addReaction(Long myId, Long reactedId, ReactedType type, RequestReactionDto requestDto) {
        return 0L;
    }

    @Override
    public Long removeReaction(Long myId, Long reactedId, ReactedType type) {
        return 0L;
    }

    @Override
    @Transactional
    public Long removeRecipeTarget(Long recipeId) {
        reactionRepository.lockRecipe(recipeId);
        existingRecipeRepository.markRemoved(recipeId);
        Instant removalDeadline = Instant.now().plus(SoftDeleteSettings.RETENTION_PERIOD);
        return reactionRepository.markRemovedByRecipe(
                recipeId, removalDeadline, ReactedType.RECIPE.name(), ReactedType.COMMENT.name());
    }

    @Override
    @Transactional
    public void removeCommentTargets(Long recipeId, List<Long> commentIds) {
        reactionRepository.lockRecipe(recipeId);
        Instant removalDeadline = Instant.now().plus(SoftDeleteSettings.RETENTION_PERIOD);

        for (Long commentId : commentIds.stream().sorted().toList()) {
            existingCommentRepository.markRemoved(commentId);
            reactionRepository.markRemovedByComment(commentId, removalDeadline, ReactedType.COMMENT.name());
        }
    }

    @Override
    @Transactional
    public void removeReactionsByUser(Long userId) {
        reactionRepository.markRemovedByUser(userId, Instant.now().plus(SoftDeleteSettings.RETENTION_PERIOD));
    }

    @Override
    @Transactional
    public void addRecipeTarget(Long recipeId) {
        existingRecipeRepository.insertIfNotExists(recipeId);
    }

    @Override
    @Transactional
    public void setRecipeBanned(Long recipeId, boolean banned) {
        existingRecipeRepository.setBanned(recipeId, banned);
    }

    @Override
    @Transactional
    public void addCommentTarget(Long commentId, Long recipeId) {
        reactionRepository.lockRecipe(recipeId);
        existingCommentRepository.addTarget(commentId, recipeId);
    }

    private void requireTarget(Long reactedId, ReactedType type) {
        if (ReactedType.COMMENT.equals(type)) {
            if (!existingCommentRepository.existsById(reactedId)) {
                throw new EntityNotFoundException("Comment with id = " + reactedId + " not found");
            }
        } else if (!existingRecipeRepository.existsById(reactedId)) {
            throw new EntityNotFoundException("Recipe with id = " + reactedId + " not found");
        }
    }
}
