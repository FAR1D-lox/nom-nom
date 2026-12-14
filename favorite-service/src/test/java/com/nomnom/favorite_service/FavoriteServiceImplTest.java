package com.nomnom.favorite_service;

import com.nomnom.favorite_service.service.impl.FavoriteServiceImpl;

import com.nomnom.favorite_service.entity.FavoriteEntity;
import com.nomnom.favorite_service.entity.FavoriteEntityId;
import com.nomnom.favorite_service.exception.InvalidFavoriteException;
import com.nomnom.favorite_service.exception.InvalidFavoritePageSizeException;
import com.nomnom.favorite_service.exception.RecipeNotFoundException;
import com.nomnom.favorite_service.exception.RecipeServiceUnavailableException;
import com.nomnom.favorite_service.grpc.RecipeClient;
import com.nomnom.favorite_service.mapper.FavoriteMapperImpl;
import com.nomnom.favorite_service.mapper.RequestAddFavoriteDto;
import com.nomnom.favorite_service.mapper.ResponseListFavoriteDto;
import com.nomnom.favorite_service.repository.FavoriteRepository;
import com.nomnom.favorite_service.repository.LifecycleCursorRepository;
import com.nomnom.recipe.grpc.RecipePreview;
import io.grpc.Status;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;

import static com.nomnom.favorite_service.service.FavoriteLifecycleService.RECIPE;
import static com.nomnom.favorite_service.service.FavoriteLifecycleService.USER;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FavoriteServiceImplTest {
    private static final long USER_ID = 3L;
    private static final long RECIPE_ID = 12L;
    private static final String TITLE = "Soup";
    private static final String URL = "https://example.test/soup";
    private static final FavoriteEntityId ID = new FavoriteEntityId(USER_ID, RECIPE_ID);
    private static final RequestAddFavoriteDto REQUEST = new RequestAddFavoriteDto(RECIPE_ID);

    @Mock private FavoriteRepository repository;
    @Mock private LifecycleCursorRepository cursors;
    @Mock private RecipeClient recipes;
    private FavoriteServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new FavoriteServiceImpl(repository, new FavoriteMapperImpl(), recipes, cursors);
    }

    @Test
    void mapsTheFirstPageInRepositoryOrder() {
        FavoriteEntity second = new FavoriteEntity(new FavoriteEntityId(USER_ID, 9L), "Salad", null, null, false, false);
        when(repository.findByIdUserIdAndDeletedAtIsNullOrderByIdRecipeIdDesc(USER_ID, PageRequest.ofSize(100)))
                .thenReturn(List.of(new FavoriteEntity(ID, TITLE, URL, null, false, false), second));

        assertEquals(List.of(new ResponseListFavoriteDto(RECIPE_ID, TITLE, URL),
                new ResponseListFavoriteDto(9L, "Salad", null)), service.getFavoriteList(USER_ID, null, 100));
    }

    @Test
    void forwardsCursorAndPageSize() {
        assertTrue(service.getFavoriteList(USER_ID, RECIPE_ID, 1).isEmpty());

        verify(repository).findByIdUserIdAndIdRecipeIdLessThanAndDeletedAtIsNullOrderByIdRecipeIdDesc(
                USER_ID, RECIPE_ID, PageRequest.ofSize(1));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 101})
    void rejectsInvalidPageSize(int size) {
        assertThrows(InvalidFavoritePageSizeException.class, () -> service.getFavoriteList(USER_ID, null, size));
        verifyNoInteractions(repository);
    }

    @Test
    void rejectsMissingRequestAndInvalidRecipeIds() {
        assertThrows(InvalidFavoriteException.class, () -> service.addFavorite(null, USER_ID));
        assertThrows(InvalidFavoriteException.class, () -> service.addFavorite(new RequestAddFavoriteDto(null), USER_ID));
        assertThrows(InvalidFavoriteException.class, () -> service.addFavorite(new RequestAddFavoriteDto(0L), USER_ID));
        verifyNoInteractions(recipes, cursors, repository);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = URL)
    void savesRecipeTitleAndPreservesAnOptionalPreviewUrl(String url) {
        RecipePreview.Builder preview = RecipePreview.newBuilder().setTitle(TITLE);
        if (url != null) {
            preview.setPreviewUrl(url);
        }
        when(recipes.getRecipePreview(RECIPE_ID)).thenReturn(preview.build());

        service.addFavorite(REQUEST, USER_ID);

        ArgumentCaptor<FavoriteEntity> captor = ArgumentCaptor.forClass(FavoriteEntity.class);
        var locks = inOrder(cursors, repository);
        locks.verify(cursors).lockTarget(USER, USER_ID);
        locks.verify(cursors).lockTarget(RECIPE, RECIPE_ID);
        locks.verify(repository).save(captor.capture());
        FavoriteEntity entity = captor.getValue();
        assertEquals(ID, entity.getId());
        assertEquals(TITLE, entity.getRecipeTitle());
        assertEquals(url, entity.getPreviewUrl());
        assertNull(entity.getDeletedAt());
    }

    @Test
    void rejectsADeletedAccount() {
        stubPreview();
        when(cursors.existsByScopeAndTargetIdAndRestoredFalse(USER, USER_ID)).thenReturn(true);

        assertThrows(AccessDeniedException.class, () -> service.addFavorite(REQUEST, USER_ID));
        verifyNoInteractions(repository);
    }

    @Test
    void rejectsARecipeMarkedDeletedLocally() {
        stubPreview();
        when(cursors.existsByScopeAndTargetIdAndRestoredFalse(USER, USER_ID)).thenReturn(false);
        when(cursors.existsByScopeAndTargetIdAndRestoredFalse(RECIPE, RECIPE_ID)).thenReturn(true);

        assertThrows(RecipeNotFoundException.class, () -> service.addFavorite(REQUEST, USER_ID));
        verifyNoInteractions(repository);
    }

    @Test
    void mapsGrpcNotFoundToRecipeNotFound() {
        when(recipes.getRecipePreview(RECIPE_ID)).thenThrow(Status.NOT_FOUND.asRuntimeException());

        assertThrows(RecipeNotFoundException.class, () -> service.addFavorite(REQUEST, USER_ID));
        verifyNoInteractions(repository, cursors);
    }

    @Test
    void preservesTheCauseOfAGrpcFailure() {
        var failure = Status.DEADLINE_EXCEEDED.asRuntimeException();
        when(recipes.getRecipePreview(RECIPE_ID)).thenThrow(failure);

        assertSame(failure, assertThrows(RecipeServiceUnavailableException.class,
                () -> service.addFavorite(REQUEST, USER_ID)).getCause());
        verifyNoInteractions(repository, cursors);
    }

    @Test
    void manuallyRemovesOnlyTheRequestedFavorite() {
        service.removeFavorite(USER_ID, RECIPE_ID);

        verify(repository).remove(ID);
    }

    private void stubPreview() {
        when(recipes.getRecipePreview(RECIPE_ID)).thenReturn(RecipePreview.newBuilder().setTitle(TITLE).build());
    }
}
