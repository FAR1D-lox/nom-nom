package com.nomnom.comment_service.service.impl;

import com.nomnom.CommentAddedEvent;
import com.nomnom.CommentRemovedEvent;
import com.nomnom.ReactionOperation;
import com.nomnom.comment_service.entity.CommentEntity;
import com.nomnom.comment_service.entity.OutboxEvent;
import com.nomnom.comment_service.mapper.CommentMapper;
import com.nomnom.comment_service.mapper.RequestAddCommentDto;
import com.nomnom.comment_service.mapper.RequestEditCommentDto;
import com.nomnom.comment_service.mapper.ResponseCommentDto;
import com.nomnom.comment_service.repository.CommentRepository;
import com.nomnom.comment_service.repository.ExistingRecipeRepository;
import com.nomnom.comment_service.repository.OutboxEventRepository;
import com.nomnom.comment_service.service.CommentService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CommentServiceImpl implements CommentService {

    private final CommentRepository commentRepository;
    private final ExistingRecipeRepository existingRecipeRepository;
    private final CommentMapper commentMapper;

    private final ObjectMapper objectMapper;
    private final OutboxEventRepository outboxEventRepository;


    @Override
    public List<ResponseCommentDto> getParentCommentsByRecipe(Long recipeId, Long cursor, int size) {
        if (size < 1 || size > 100)
            throw new IllegalArgumentException("Size must be between 1 and 100");
        if (!existingRecipeRepository.existsById(recipeId))
            throw new EntityNotFoundException("Recipe with id = " + recipeId + " doesn't exist");
        List<CommentEntity> comments = cursor == null
                ? commentRepository.findByRecipeIdAndParentIdIsNullOrderByIdDesc(
                        recipeId, PageRequest.of(0, size))
                : commentRepository.findByRecipeIdAndParentIdIsNullAndIdLessThanOrderByIdDesc(
                        recipeId, cursor, PageRequest.of(0, size));

        return comments.stream().map(commentMapper::toResponseDto).toList();
    }

    @Override
    public List<ResponseCommentDto> getChildCommentsByRecipeAndParent(Long recipeId, Long parentId, Long cursor, int size) {
        if (size < 1 || size > 100)
            throw new IllegalArgumentException("Size must be between 1 and 100");
        if (!existingRecipeRepository.existsById(recipeId))
            throw new EntityNotFoundException("Recipe with id = " + recipeId + " doesn't exist");
        if (!commentRepository.existsByIdAndRecipeId(parentId, recipeId))
            throw new EntityNotFoundException("Parent comment not found");
        List<CommentEntity> comments = cursor == null
                ? commentRepository.findByRecipeIdAndParentIdOrderByIdDesc(
                        recipeId, parentId, PageRequest.of(0, size))
                : commentRepository.findByRecipeIdAndParentIdAndIdLessThanOrderByIdDesc(
                        recipeId, parentId, cursor, PageRequest.of(0, size));

        return comments.stream().map(commentMapper::toResponseDto).toList();
    }

    @Override
    @Transactional
    public ResponseCommentDto addComment(Long userId, Long recipeId, RequestAddCommentDto addDto) {
        if (!existingRecipeRepository.existsById(recipeId))
            throw new EntityNotFoundException("Recipe with id = " + recipeId + " doesn't exist");

        if (addDto.parentId() != null &&
                !commentRepository.existsByIdAndRecipeId(addDto.parentId(), recipeId)) {
            throw new EntityNotFoundException("Parent comment not found");
        }

        CommentEntity comment = commentMapper.dtoToEntity(addDto, recipeId, userId);
        CommentEntity saved = commentRepository.save(comment);

        CommentAddedEvent payload = new CommentAddedEvent(recipeId);
        OutboxEvent event = new OutboxEvent();
        event.setAggregateType("COMMENT");
        event.setAggregateId(saved.getRecipeId());
        event.setEventType("COMMENT_ADDED");
        event.setPayload(objectMapper.writeValueAsString(payload));

        outboxEventRepository.save(event);

        return commentMapper.toResponseDto(saved);
    }

    @Override
    @Transactional
    public ResponseCommentDto editComment(Long userId, Long recipeId, Long commentId, RequestEditCommentDto editDto) {
        if (!existingRecipeRepository.existsById(recipeId))
            throw new EntityNotFoundException("Recipe with id = " + recipeId + " doesn't exist");

        CommentEntity comment = commentRepository.findByIdAndRecipeId(commentId, recipeId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Comment with id = " + commentId + " not found"));

        if (!userId.equals(comment.getAuthorId()))
            throw new AccessDeniedException("You cannot edit another user's comment");

        commentMapper.updateFromEditDto(comment, editDto);
        return commentMapper.toResponseDto(comment);
    }

    @Override
    @Transactional
    public void removeComment(Long userId, Long recipeId, Long commentId) {
        if (!existingRecipeRepository.existsById(recipeId))
            throw new EntityNotFoundException("Recipe with id = " + recipeId + " doesn't exist");
        CommentEntity comment = commentRepository.findByIdAndRecipeId(commentId, recipeId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Comment with id = " + commentId + " not found"
                ));
        if (!userId.equals(comment.getAuthorId()))
            throw new AccessDeniedException("You cannot delete another user's comment");

        Long deletedCount = commentRepository.deleteCommentTree(commentId);
        CommentRemovedEvent payload = new CommentRemovedEvent(recipeId, deletedCount);
        OutboxEvent event = new OutboxEvent();
        event.setAggregateId(recipeId);
        event.setAggregateType("COMMENT");
        event.setEventType("COMMENT_REMOVED");
        event.setPayload(objectMapper.writeValueAsString(payload));

        outboxEventRepository.save(event);
    }

    @Override
    public void updateCommentReactions(Long recipeId, Long commentId, ReactionOperation reactionOperation) {

    }
}
