package com.nomnom.comment_service.service.impl;

import com.nomnom.ReactionChangedEvent;
import com.nomnom.NotificationEvent;
import com.nomnom.NotificationMilestones;
import com.nomnom.ReactionType;
import com.nomnom.SoftDeleteSettings;
import com.nomnom.CommentAddedEvent;
import com.nomnom.CommentRemovedEvent;
import com.nomnom.comment_service.entity.CommentEntity;
import com.nomnom.comment_service.entity.ExistingRecipe;
import com.nomnom.comment_service.entity.OutboxEvent;
import com.nomnom.comment_service.mapper.CommentMapper;
import com.nomnom.comment_service.mapper.RequestAddCommentDto;
import com.nomnom.comment_service.mapper.RequestEditCommentDto;
import com.nomnom.comment_service.mapper.ResponseCommentDto;
import com.nomnom.comment_service.repository.CommentRepository;
import com.nomnom.comment_service.repository.ExistingRecipeRepository;
import com.nomnom.comment_service.repository.OutboxEventRepository;
import com.nomnom.comment_service.repository.RemovedUserRepository;
import com.nomnom.comment_service.service.CommentService;
import com.nomnom.comment_service.exception.CommentNotFoundException;
import com.nomnom.comment_service.exception.InvalidCommentPageSizeException;
import com.nomnom.comment_service.exception.RecipeNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CommentServiceImpl implements CommentService {

    private static final int CURSOR_PAGE_NUMBER = 0;
    private static final int MIN_PAGE_SIZE = 1;
    private static final int MAX_PAGE_SIZE = 100;

    private final CommentRepository commentRepository;
    private final ExistingRecipeRepository existingRecipeRepository;
    private final CommentMapper commentMapper;

    private final ObjectMapper objectMapper;
    private final OutboxEventRepository outboxEventRepository;
    private final RemovedUserRepository removedUserRepository;


    @Override
    public List<ResponseCommentDto> getParentCommentsByRecipe(Long recipeId, Long cursor, int size) {
        if (size < MIN_PAGE_SIZE || size > MAX_PAGE_SIZE)
            throw new InvalidCommentPageSizeException("Size must be between " + MIN_PAGE_SIZE + " and " + MAX_PAGE_SIZE);
        ExistingRecipe recipe = existingRecipeRepository.findById(recipeId)
                .orElseThrow(() -> new RecipeNotFoundException("Recipe with id = " + recipeId + " doesn't exist"));
        if (recipe.isBanned())
            throw new AccessDeniedException("Recipe with id = " + recipeId + " has banned");
        List<CommentEntity> comments = cursor == null
                ? commentRepository.findByRecipeIdAndParentIdIsNullOrderByIdDesc(
                        recipeId, PageRequest.of(CURSOR_PAGE_NUMBER, size))
                : commentRepository.findByRecipeIdAndParentIdIsNullAndIdLessThanOrderByIdDesc(
                        recipeId, cursor, PageRequest.of(CURSOR_PAGE_NUMBER, size));

        return comments.stream().map(commentMapper::toResponseDto).toList();
    }

    @Override
    public List<ResponseCommentDto> getChildCommentsByRecipeAndParent(Long recipeId, Long parentId, Long cursor, int size) {
        if (size < MIN_PAGE_SIZE || size > MAX_PAGE_SIZE)
            throw new InvalidCommentPageSizeException("Size must be between " + MIN_PAGE_SIZE + " and " + MAX_PAGE_SIZE);
        ExistingRecipe recipe = existingRecipeRepository.findById(recipeId)
                .orElseThrow(() -> new RecipeNotFoundException("Recipe with id = " + recipeId + " doesn't exist"));
        if (recipe.isBanned())
            throw new AccessDeniedException("Recipe with id = " + recipeId + " has banned");
        if (!commentRepository.existsByIdAndRecipeId(parentId, recipeId))
            throw new CommentNotFoundException("Parent comment not found");

        List<CommentEntity> comments = cursor == null
                ? commentRepository.findByRecipeIdAndParentIdOrderByIdDesc(
                        recipeId, parentId, PageRequest.of(CURSOR_PAGE_NUMBER, size))
                : commentRepository.findByRecipeIdAndParentIdAndIdLessThanOrderByIdDesc(
                        recipeId, parentId, cursor, PageRequest.of(CURSOR_PAGE_NUMBER, size));

        return comments.stream().map(commentMapper::toResponseDto).toList();
    }

    @Override
    @Transactional
    public ResponseCommentDto addComment(Long userId, Long recipeId, RequestAddCommentDto addDto) {
        requireActiveUser(userId);
        commentRepository.lockRecipe(recipeId);
        ExistingRecipe recipe = existingRecipeRepository.findById(recipeId)
                .orElseThrow(() -> new RecipeNotFoundException("Recipe with id = " + recipeId + " doesn't exist"));
        if (recipe.isBanned())
            throw new AccessDeniedException("Recipe with id = " + recipeId + " has banned");

        CommentEntity parent = addDto.parentId() == null ? null
                : commentRepository.findByIdAndRecipeId(addDto.parentId(), recipeId)
                        .orElseThrow(() -> new CommentNotFoundException("Parent comment not found"));

        CommentEntity comment = commentMapper.dtoToEntity(addDto, recipeId, userId);
        CommentEntity saved = commentRepository.save(comment);

        if (parent != null) {
            commentRepository.incrementAncestorsCommentsCount(
                    addDto.parentId(), recipeId
            );
            if (!userId.equals(parent.getAuthorId())) {
                NotificationEvent event = new NotificationEvent(
                        parent.getAuthorId(), saved.getId(), "Someone replied to your comment");
                enqueue(saved.getId(), OutboxEvent.COMMENT_ANSWERED, objectMapper.writeValueAsString(event));
            }
        }

        enqueue(recipeId, OutboxEvent.COMMENT_ADDED,
                objectMapper.writeValueAsString(new CommentAddedEvent(recipeId, saved.getId(), null)));

        return commentMapper.toResponseDto(saved);
    }

    @Override
    @Transactional
    public ResponseCommentDto editComment(Long userId, Long recipeId, Long commentId, RequestEditCommentDto editDto) {
        requireActiveUser(userId);
        commentRepository.lockRecipe(recipeId);
        ExistingRecipe recipe = existingRecipeRepository.findById(recipeId)
                .orElseThrow(() -> new RecipeNotFoundException("Recipe with id = " + recipeId + " doesn't exist"));
        if (recipe.isBanned())
            throw new AccessDeniedException("Recipe with id = " + recipeId + " has banned");

        CommentEntity comment = commentRepository.findByIdAndRecipeId(commentId, recipeId)
                .orElseThrow(() -> new CommentNotFoundException(
                        "Comment with id = " + commentId + " not found"));

        if (!userId.equals(comment.getAuthorId()))
            throw new AccessDeniedException("You cannot edit another user's comment");

        commentMapper.updateFromEditDto(comment, editDto);
        return commentMapper.toResponseDto(comment);
    }

    @Override
    @Transactional
    public void removeComment(Long userId, Long recipeId, Long commentId) {
        requireActiveUser(userId);
        commentRepository.lockRecipe(recipeId);
        ExistingRecipe recipe = existingRecipeRepository.findById(recipeId)
                .orElseThrow(() -> new RecipeNotFoundException("Recipe with id = " + recipeId + " doesn't exist"));
        if (recipe.isBanned())
            throw new AccessDeniedException("Recipe with id = " + recipeId + " has banned");
        CommentEntity comment = commentRepository.findByIdAndRecipeId(commentId, recipeId)
                .orElseThrow(() -> new CommentNotFoundException(
                        "Comment with id = " + commentId + " not found"
                ));
        if (!userId.equals(comment.getAuthorId()))
            throw new AccessDeniedException("You cannot remove another user's comment");

        commentRepository.markManuallyRemoved(commentId);
        removeCommentTrees(recipeId, commentId, null);
    }

    @Override
    @Transactional
    public void removeCommentsByRecipe(Long recipeId) {
        List<Long> removed = commentRepository.markRemovedByRecipe(recipeId, Instant.now().plus(SoftDeleteSettings.RETENTION_PERIOD));
        enqueueCommentRemoval(recipeId, removed);
    }

    @Override
    @Transactional
    public void removeCommentsByUser(Long userId) {
        commentRepository.lockUser(userId);
        removedUserRepository.markRemoved(userId);
        for (Long recipeId : commentRepository.findRecipeIdsByAuthorId(userId)) {
            commentRepository.lockRecipe(recipeId);
            removeCommentTrees(recipeId, null, userId);
        }
    }

    private void removeCommentTrees(Long recipeId, Long commentId, Long authorId) {
        boolean removeByAuthor = commentId == null;
        Long targetId = removeByAuthor ? authorId : commentId;
        Instant removalDeadline = Instant.now().plus(SoftDeleteSettings.RETENTION_PERIOD);
        List<Long> removed = commentRepository.markTreesRemoved(recipeId, targetId, removeByAuthor, removalDeadline);

        enqueueCommentRemoval(recipeId, removed);
    }

    private void enqueueCommentRemoval(Long recipeId, List<Long> commentIds) {
        if (!commentIds.isEmpty()) {
            CommentRemovedEvent event = new CommentRemovedEvent(recipeId, commentIds, null);
            enqueue(recipeId, OutboxEvent.COMMENT_REMOVED, objectMapper.writeValueAsString(event));
        }
    }

    private void enqueue(Long aggregateId, String eventType, String payload) {
        OutboxEvent event = new OutboxEvent();
        event.setAggregateId(aggregateId);
        event.setAggregateType(OutboxEvent.AGGREGATE_TYPE);
        event.setEventType(eventType);
        event.setPayload(payload);
        outboxEventRepository.save(event);
    }

    private void requireActiveUser(Long userId) {
        commentRepository.lockUser(userId);
        if (removedUserRepository.existsById(userId)) {
            throw new AccessDeniedException("User with id = " + userId + " has been removed");
        }
    }

    @Override
    @Transactional
    public void updateCommentReactions(ReactionChangedEvent event) {
        if (event.eventId() == null) {
            throw new IllegalArgumentException("Reaction event ID is required");
        }
        if (commentRepository.recordReactionEvent(event.eventId()) == 0) {
            return;
        }

        ReactionType previousReaction = event.previousReaction();
        ReactionType currentReaction = event.reaction();
        int likesChange = countChange(ReactionType.LIKE, previousReaction, currentReaction);
        int dislikesChange = countChange(ReactionType.DISLIKE, previousReaction, currentReaction);
        if (likesChange != 0 || dislikesChange != 0) {
            commentRepository.updateReactionCounts(event.targetId(), likesChange, dislikesChange)
                    .ifPresent(change -> NotificationMilestones.crossed(change.getPreviousCount(), change.getCurrentCount())
                            .forEach(threshold -> outboxEventRepository.enqueueMilestone(event.targetId(),
                                    change.getUserId(), threshold, "Your comment reached " + threshold + " likes")));
        }
    }

    private int countChange(ReactionType type, ReactionType previousReaction, ReactionType currentReaction) {
        return (currentReaction == type ? 1 : 0) - (previousReaction == type ? 1 : 0);
    }

    @Override
    @Transactional
    public void restoreCommentsByUser(Long userId) {
        commentRepository.lockUser(userId);
        removedUserRepository.deleteById(userId);
        commentRepository.findAllRecipeIdsByAuthor(userId).forEach(this::restoreCommentsByRecipe);
    }

    @Override
    @Transactional
    public void restoreCommentsByRecipe(Long recipeId) {
        commentRepository.lockRecipe(recipeId);
        if (!existingRecipeRepository.existsById(recipeId)) {
            return;
        }
        List<Long> restored = commentRepository.restoreEligible(recipeId);
        if (!restored.isEmpty()) {
            commentRepository.recountDescendants(recipeId);
            restored.forEach(commentId -> enqueue(recipeId, OutboxEvent.COMMENT_RESTORED,
                    objectMapper.writeValueAsString(new CommentAddedEvent(recipeId, commentId, null))));
        }
    }
}
