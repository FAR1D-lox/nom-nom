package com.nomnom.reaction_service.service.impl;

import com.nomnom.ReactionChangedEvent;
import com.nomnom.reaction_service.entity.OutboxEvent;
import com.nomnom.reaction_service.repository.OutboxEventRepository;
import com.nomnom.reaction_service.repository.RemovedReaction;
import tools.jackson.databind.ObjectMapper;
import com.nomnom.reaction_service.exception.ReactionTargetNotFoundException;
import com.nomnom.reaction_service.exception.InvalidReactionException;
import com.nomnom.reaction_service.repository.RemovedUserRepository;
import com.nomnom.SoftDeleteSettings;
import com.nomnom.reaction_service.entity.ExistingRecipe;
import com.nomnom.reaction_service.entity.ReactionEntity;
import com.nomnom.reaction_service.entity.ReactionId;
import com.nomnom.reaction_service.enums.ReactedType;
import com.nomnom.ReactionType;
import com.nomnom.reaction_service.mapper.ReactionMapper;
import com.nomnom.reaction_service.mapper.RequestReactionDto;
import com.nomnom.reaction_service.mapper.ResponseReactionsDto;
import com.nomnom.reaction_service.mapper.ResponseUserReactionDto;
import com.nomnom.reaction_service.repository.ExistingCommentRepository;
import com.nomnom.reaction_service.repository.ExistingRecipeRepository;
import com.nomnom.reaction_service.repository.ReactionRepository;
import com.nomnom.reaction_service.service.ReactionService;
import org.springframework.security.access.AccessDeniedException;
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
    private final ReactionMapper mapper;
    private final RemovedUserRepository removedUserRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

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
        return new ResponseUserReactionDto(reactionRepository.getUserReaction(myId, reactedId, type));
    }

    @Override
    @Transactional
    public void addReaction(Long myId, Long reactedId, ReactedType type, RequestReactionDto requestDto) {
        if (requestDto == null || requestDto.reaction() == null) {
            throw new InvalidReactionException("Reaction type is required");
        }
        lockActiveUser(myId);
        lockTarget(reactedId, type);

        ReactionEntity reaction = mapper.dtoToEntity(myId, reactedId, type, requestDto);
        ReactionId id = reaction.getId();
        ReactionType previousReaction = reactionRepository.getUserReaction(myId, reactedId, type);
        int updated = reactionRepository.upsertReaction(id.getUserId(), id.getReactedId(), id.getType().name(),
                reaction.getReaction().name());
        if (updated > 0) {
            enqueueReactionChange(type, new ReactionChangedEvent(reactedId, myId, previousReaction, reaction.getReaction(), null));
        }
    }

    @Override
    @Transactional
    public void removeReaction(Long myId, Long reactedId, ReactedType type) {
        lockActiveUser(myId);
        lockTarget(reactedId, type);
        ReactionType previousReaction = reactionRepository.getUserReaction(myId, reactedId, type);
        int updated = reactionRepository.deleteActiveReaction(myId, reactedId, type.name());
        if (updated > 0) {
            enqueueReactionChange(type, new ReactionChangedEvent(reactedId, myId, previousReaction, null, null));
        }
    }

    @Override
    @Transactional
    public void removeRecipeTarget(Long recipeId) {
        reactionRepository.lockRecipe(recipeId);
        existingRecipeRepository.markRemoved(recipeId);
        Instant removalDeadline = Instant.now().plus(SoftDeleteSettings.RETENTION_PERIOD);
        enqueueRemovedReactions(reactionRepository.markRemovedByRecipe(
                recipeId, removalDeadline, ReactedType.RECIPE.name(), ReactedType.COMMENT.name()));
    }

    @Override
    @Transactional
    public void removeCommentTargets(Long recipeId, List<Long> commentIds) {
        reactionRepository.lockRecipe(recipeId);
        Instant removalDeadline = Instant.now().plus(SoftDeleteSettings.RETENTION_PERIOD);

        for (Long commentId : commentIds.stream().sorted().toList()) {
            existingCommentRepository.markRemoved(commentId);
            enqueueRemovedReactions(reactionRepository.markRemovedByComment(
                    commentId, removalDeadline, ReactedType.COMMENT.name()));
        }
    }

    @Override
    @Transactional
    public void removeReactionsByUser(Long userId) {
        reactionRepository.lockUser(userId);
        removedUserRepository.markRemoved(userId);
        enqueueRemovedReactions(reactionRepository.markRemovedByUser(
                userId, Instant.now().plus(SoftDeleteSettings.RETENTION_PERIOD)));
    }

    @Override
    @Transactional
    public void addRecipeTarget(Long recipeId) {
        existingRecipeRepository.insertIfNotExists(recipeId);
    }

    @Override
    @Transactional
    public void setRecipeBanned(Long recipeId, boolean banned) {
        reactionRepository.lockRecipe(recipeId);
        existingRecipeRepository.setBanned(recipeId, banned);
    }

    @Override
    @Transactional
    public void addCommentTarget(Long commentId, Long recipeId) {
        reactionRepository.lockRecipe(recipeId);
        existingCommentRepository.addTarget(commentId, recipeId);
    }

    private void enqueueRemovedReactions(List<RemovedReaction> removedReactions) {
        for (RemovedReaction removed : removedReactions) {
            ReactionChangedEvent event = new ReactionChangedEvent(
                    removed.getTargetId(), removed.getUserId(), ReactionType.valueOf(removed.getReaction()), null, null);
            enqueueReactionChange(ReactedType.valueOf(removed.getTargetType()), event);
        }
    }

    private void enqueueReactionChange(ReactedType targetType, ReactionChangedEvent change) {
        boolean removed = change.reaction() == null;
        String eventType = switch (targetType) {
            case RECIPE -> removed ? OutboxEvent.RECIPE_REACTION_REMOVED : OutboxEvent.RECIPE_REACTION_ADDED;
            case COMMENT -> removed ? OutboxEvent.COMMENT_REACTION_REMOVED : OutboxEvent.COMMENT_REACTION_ADDED;
        };

        OutboxEvent event = new OutboxEvent();
        event.setAggregateId(change.targetId());
        event.setAggregateType(targetType.name());
        event.setEventType(eventType);
        event.setPayload(objectMapper.writeValueAsString(change));
        outboxEventRepository.save(event);
    }

    private void lockActiveUser(Long userId) {
        reactionRepository.lockUser(userId);
        if (removedUserRepository.existsById(userId)) {
            throw new AccessDeniedException("User with id = " + userId + " has been removed");
        }
    }

    private void lockTarget(Long reactedId, ReactedType type) {
        Long recipeId = getTargetRecipeId(reactedId, type);
        reactionRepository.lockRecipe(recipeId);
        requireTarget(reactedId, type);
    }

    private void requireTarget(Long reactedId, ReactedType type) {
        Long recipeId = getTargetRecipeId(reactedId, type);
        ExistingRecipe recipe = existingRecipeRepository.findById(recipeId)
                .orElseThrow(() -> new ReactionTargetNotFoundException("Recipe with id = " + recipeId + " not found"));
        if (recipe.isBanned()) {
            throw new AccessDeniedException("Recipe with id = " + recipeId + " is banned");
        }
    }

    private Long getTargetRecipeId(Long reactedId, ReactedType type) {
        if (type == ReactedType.RECIPE) {
            return reactedId;
        }
        return existingCommentRepository.findRecipeId(reactedId)
                .orElseThrow(() -> new ReactionTargetNotFoundException("Comment with id = " + reactedId + " not found"));
    }

    @Override
    @Transactional
    public void restoreRecipeTarget(Long recipeId) {
        reactionRepository.lockRecipe(recipeId);
        existingRecipeRepository.restore(recipeId);
        restoreEligibleReactions(recipeId);
    }

    @Override
    @Transactional
    public void restoreCommentTarget(Long recipeId, Long commentId) {
        reactionRepository.lockRecipe(recipeId);
        existingCommentRepository.addTarget(commentId, recipeId);
        existingCommentRepository.restore(commentId);
        restoreEligibleReactions(recipeId);
    }

    @Override
    @Transactional
    public void restoreReactionsByUser(Long userId) {
        reactionRepository.lockUser(userId);
        removedUserRepository.deleteById(userId);
        for (Long recipeId : reactionRepository.findRemovedRecipeIdsByUser(userId)) {
            reactionRepository.lockRecipe(recipeId);
            restoreEligibleReactions(recipeId);
        }
    }

    private void restoreEligibleReactions(Long recipeId) {
        for (RemovedReaction restored : reactionRepository.restoreEligibleByRecipe(recipeId)) {
            enqueueReactionChange(ReactedType.valueOf(restored.getTargetType()), new ReactionChangedEvent(
                    restored.getTargetId(), restored.getUserId(), null, ReactionType.valueOf(restored.getReaction()), null));
        }
    }
}
