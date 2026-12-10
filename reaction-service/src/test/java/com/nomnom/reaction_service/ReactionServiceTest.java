package com.nomnom.reaction_service;

import com.nomnom.reaction_service.repository.OutboxEventRepository;
import tools.jackson.databind.json.JsonMapper;
import com.nomnom.ReactionType;
import com.nomnom.reaction_service.entity.ExistingRecipe;
import com.nomnom.reaction_service.enums.ReactedType;
import com.nomnom.reaction_service.exception.InvalidReactionException;
import com.nomnom.reaction_service.mapper.ReactionMapperImpl;
import com.nomnom.reaction_service.mapper.RequestReactionDto;
import com.nomnom.reaction_service.repository.ExistingCommentRepository;
import com.nomnom.reaction_service.repository.ExistingRecipeRepository;
import com.nomnom.reaction_service.repository.ReactionRepository;
import com.nomnom.reaction_service.repository.RemovedUserRepository;
import com.nomnom.reaction_service.service.impl.ReactionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReactionServiceTest {

    private static final long USER_ID = 4L;
    private static final long RECIPE_ID = 9L;
    private static final long COMMENT_ID = 12L;

    @Mock
    private ReactionRepository reactions;
    @Mock
    private ExistingCommentRepository comments;
    @Mock
    private ExistingRecipeRepository recipes;
    @Mock
    private RemovedUserRepository removedUsers;

    @Mock
    private OutboxEventRepository outboxEvents;

    private ReactionServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ReactionServiceImpl(reactions, comments, recipes, new ReactionMapperImpl(), removedUsers,
                outboxEvents, JsonMapper.builder().build());
    }

    @Test
    void upsertsReactionUsingTheCommentIdAndItsRecipeLock() {
        when(comments.findRecipeId(COMMENT_ID)).thenReturn(Optional.of(RECIPE_ID));
        when(recipes.findById(RECIPE_ID)).thenReturn(Optional.of(new ExistingRecipe(RECIPE_ID, false, false)));

        service.addReaction(USER_ID, COMMENT_ID, ReactedType.COMMENT, new RequestReactionDto(ReactionType.DISLIKE));

        verify(reactions).lockRecipe(RECIPE_ID);
        verify(reactions).upsertReaction(USER_ID, COMMENT_ID, ReactedType.COMMENT.name(), ReactionType.DISLIKE.name());
    }

    @Test
    void rejectsRequestWithoutAReactionType() {
        assertThrows(InvalidReactionException.class,
                () -> service.addReaction(USER_ID, RECIPE_ID, ReactedType.RECIPE, new RequestReactionDto(null)));

        verifyNoInteractions(reactions);
    }

    @Test
    void rejectsReactionFromARemovedUser() {
        when(removedUsers.existsById(USER_ID)).thenReturn(true);

        assertThrows(AccessDeniedException.class,
                () -> service.addReaction(USER_ID, RECIPE_ID, ReactedType.RECIPE, new RequestReactionDto(ReactionType.LIKE)));

        verifyNoInteractions(recipes, comments);
    }

    @Test
    void softDeletesReactionsWhenRecipeIsRemoved() {
        service.removeRecipeTarget(RECIPE_ID);

        verify(recipes).markRemoved(RECIPE_ID);
        verify(reactions).markRemovedByRecipe(eq(RECIPE_ID), any(Instant.class),
                eq(ReactedType.RECIPE.name()), eq(ReactedType.COMMENT.name()));
    }
}
