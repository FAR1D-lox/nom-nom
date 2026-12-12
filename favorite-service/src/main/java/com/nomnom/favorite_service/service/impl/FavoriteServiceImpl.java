package com.nomnom.favorite_service.service.impl;

import com.nomnom.favorite_service.entity.FavoriteEntity;
import com.nomnom.favorite_service.entity.FavoriteEntityId;
import com.nomnom.favorite_service.exception.InvalidFavoriteException;
import com.nomnom.favorite_service.exception.InvalidFavoritePageSizeException;
import com.nomnom.favorite_service.exception.RecipeNotFoundException;
import com.nomnom.favorite_service.exception.RecipeServiceUnavailableException;
import com.nomnom.favorite_service.grpc.RecipeClient;
import com.nomnom.favorite_service.mapper.FavoriteMapper;
import com.nomnom.favorite_service.mapper.RequestAddFavoriteDto;
import com.nomnom.favorite_service.mapper.ResponseListFavoriteDto;
import com.nomnom.favorite_service.repository.FavoriteRepository;
import com.nomnom.favorite_service.repository.LifecycleCursorRepository;
import com.nomnom.favorite_service.service.FavoriteLifecycleService;
import com.nomnom.favorite_service.service.FavoriteService;
import com.nomnom.recipe.grpc.RecipePreview;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class FavoriteServiceImpl implements FavoriteService {

    private static final int MIN_PAGE_SIZE = 1;
    private static final int MAX_PAGE_SIZE = 100;

    private final FavoriteRepository favoriteRepository;
    private final FavoriteMapper favoriteMapper;
    private final RecipeClient recipeClient;
    private final LifecycleCursorRepository cursors;

    @Override
    @Transactional(readOnly = true)
    public List<ResponseListFavoriteDto> getFavoriteList(Long userId, Long cursor, int size) {
        if (size < MIN_PAGE_SIZE || size > MAX_PAGE_SIZE) {
            throw new InvalidFavoritePageSizeException(
                    "Size must be between " + MIN_PAGE_SIZE + " and " + MAX_PAGE_SIZE);
        }

        PageRequest page = PageRequest.ofSize(size);
        List<FavoriteEntity> favorites = cursor == null
                ? favoriteRepository.findByIdUserIdAndDeletedAtIsNullOrderByIdRecipeIdDesc(userId, page)
                : favoriteRepository.findByIdUserIdAndIdRecipeIdLessThanAndDeletedAtIsNullOrderByIdRecipeIdDesc(
                        userId, cursor, page);
        return favorites.stream().map(favoriteMapper::fromEntityToListResponseDto).toList();
    }

    @Override
    @Transactional
    public void addFavorite(RequestAddFavoriteDto addDto, Long userId) {
        if (addDto == null || addDto.recipeId() == null || addDto.recipeId() <= 0) {
            throw new InvalidFavoriteException("A positive recipe ID is required");
        }

        Long recipeId = addDto.recipeId();
        RecipePreview preview = getRecipePreview(recipeId);
        cursors.lockTarget(FavoriteLifecycleService.USER, userId);
        cursors.lockTarget(FavoriteLifecycleService.RECIPE, recipeId);

        if (cursors.existsByScopeAndTargetIdAndRestoredFalse(FavoriteLifecycleService.USER, userId)) {
            throw new AccessDeniedException("User account is unavailable");
        }
        if (cursors.existsByScopeAndTargetIdAndRestoredFalse(FavoriteLifecycleService.RECIPE, recipeId)) {
            throw new RecipeNotFoundException("Recipe with id = " + recipeId + " is unavailable");
        }

        String previewUrl = preview.hasPreviewUrl() ? preview.getPreviewUrl() : null;
        favoriteRepository.save(favoriteMapper.toEntity(addDto, preview.getTitle(), previewUrl, userId));
    }

    @Override
    @Transactional
    public void removeFavorite(Long userId, Long recipeId) {
        favoriteRepository.remove(new FavoriteEntityId(userId, recipeId));
    }

    private RecipePreview getRecipePreview(Long recipeId) {
        try {
            return recipeClient.getRecipePreview(recipeId);
        } catch (StatusRuntimeException ex) {
            if (ex.getStatus().getCode() == Status.Code.NOT_FOUND) {
                throw new RecipeNotFoundException("Recipe with id = " + recipeId + " is unavailable");
            }
            throw new RecipeServiceUnavailableException("Could not retrieve recipe details", ex);
        }
    }
}
