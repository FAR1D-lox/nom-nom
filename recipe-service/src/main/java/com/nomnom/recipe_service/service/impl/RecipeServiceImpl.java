package com.nomnom.recipe_service.service.impl;

import com.nomnom.ingredient.grpc.IngredientInfo;
import com.nomnom.ingredient.grpc.IngredientResponseAllExist;
import com.nomnom.ingredient.grpc.IngredientsAllResponseTitle;
import com.nomnom.recipe_service.entity.OutboxEvent;
import com.nomnom.recipe_service.exception.RecipeNotFoundException;
import com.nomnom.recipe_service.grpc.IngredientClient;
import com.nomnom.recipe_service.entity.RecipeEntity;
import com.nomnom.recipe_service.entity.RecipeIngredientEntity;
import com.nomnom.recipe_service.entity.RecipeIngredientId;
import com.nomnom.recipe_service.enums.RecipeStatus;
import com.nomnom.recipe_service.exception.EntityEmptyException;
import com.nomnom.recipe_service.exception.ResourceBannedException;
import com.nomnom.recipe_service.exception.RoleAlreadyAssignedException;
import com.nomnom.recipe_service.mapper.*;
import com.nomnom.recipe_service.repository.OutboxEventRepository;
import com.nomnom.recipe_service.repository.RecipeIngredientRepository;
import com.nomnom.recipe_service.repository.RecipeRepository;
import com.nomnom.recipe_service.service.RecipeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class RecipeServiceImpl implements RecipeService {

    private final RecipeRepository recipeRepository;
    private final RecipeIngredientRepository recipeIngredientRepository;
    private final RecipeMapper mapper;
    private final IngredientClient grpcToIngredientService;
    private final OutboxEventRepository outboxEventRepository;


    @Override
    public ResponseRecipeDto getRecipe(Long recipeId) {
        RecipeEntity recipe = recipeRepository.findByIdAndStatusNot(recipeId, RecipeStatus.REMOVED)
                .orElseThrow(() -> new RecipeNotFoundException("Recipe with id = " + recipeId + " not found"));

        log.info("Recipe with id = {} found", recipeId);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();

        Long currentUserId = null;
        boolean isAdmin = false;
        if (auth != null && auth.isAuthenticated()) {

            try {
                currentUserId = Long.valueOf(auth.getName());
            } catch (NumberFormatException e) {
                log.warn("Failed to parse userId from auth principal: {}", auth.getName());
            }

            isAdmin = auth.getAuthorities().stream()
                    .anyMatch(a ->
                            a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_MODERATOR"));
        }

        boolean isCreator = currentUserId != null &&
                currentUserId.equals(recipe.getCreatorId());
        boolean isPrivilegedUser = isCreator || isAdmin;

        if (recipe.getStatus().equals(RecipeStatus.BANNED)) {
            if (!isPrivilegedUser)
                throw new ResourceBannedException("Recipe with id = " + recipeId + " has banned");
            else {
                List<ResponseRecipeIngredientDto> responseIngredients = getIngredients(recipeId);
                return mapper.toResponseDto(recipe, responseIngredients, true);
            }
        }
        List<ResponseRecipeIngredientDto> responseIngredients = getIngredients(recipeId);
        return mapper.toResponseDto(recipe, responseIngredients, false);
    }

    private List<ResponseRecipeIngredientDto> getIngredients(Long recipeId) {
        List<RecipeIngredientEntity> ingredients = recipeIngredientRepository.findAllByRecipeId(recipeId);
        if (ingredients.isEmpty())
            return List.of();

        List<Long> ingredientsIds = ingredients.stream().map(x -> x.getId().getIngredientId()).toList();
        IngredientsAllResponseTitle ingredientsTitles = grpcToIngredientService.getIngredientById(ingredientsIds);
        Map<Long, IngredientInfo> ingredientsMap = ingredientsTitles.getIngredientsIdTitleList()
                .stream().collect(Collectors.toMap(IngredientInfo::getId, Function.identity()));
        return ingredients.stream().map(
                ing -> {
                    IngredientInfo info = ingredientsMap.get(
                            ing.getId().getIngredientId()
                    );
                    return new ResponseRecipeIngredientDto(
                            info.getId(),
                            info.getTitle(),
                            ing.getQuantity(),
                            ing.getUnitOfAccount()
                    );
                }).toList();
    }

    @Override
    @Transactional
    public ResponseRecipeDto editRecipe(Long userId, Long recipeId, RequestRecipeEditDto editDto) {
        RecipeEntity recipe = recipeRepository.findByIdAndStatusNot(recipeId, RecipeStatus.REMOVED)
                .orElseThrow(() -> new RecipeNotFoundException("Recipe with id = " + recipeId + " not found"));
        if (!recipe.getCreatorId().equals(userId))
            throw new AccessDeniedException("You are not have permission to edit someone else's recipe");
        mapper.updateEntityFromDto(editDto, recipe);
        RecipeEntity updatedRecipe = recipeRepository.saveAndFlush(recipe);

        if (editDto.ingredients() != null && !editDto.ingredients().isEmpty()) {

            List<Long> ingredientsIds = editDto.ingredients().stream()
                            .map(RecipeIngredientDto::ingredientId).toList();
            IngredientResponseAllExist response =
                    grpcToIngredientService.getIsIngredientsAllExist(ingredientsIds);
            if (!response.getExists())
                throw new EntityEmptyException("Some ingredients from the list do not exist");

            recipeIngredientRepository.deleteAllByRecipeId(recipeId);

            List<RecipeIngredientEntity> ingredients = editDto.ingredients()
                    .stream()
                    .map(dto -> RecipeIngredientEntity.builder()
                            .id(new RecipeIngredientId(recipeId, dto.ingredientId()))
                            .quantity(dto.quantity())
                            .unitOfAccount(dto.unitOfAccount())
                            .build()
                    ).toList();
            recipeIngredientRepository.saveAll(ingredients);
        }

        List<ResponseRecipeIngredientDto> currentIngredients = getIngredients(recipeId);
        return mapper.toResponseDto(updatedRecipe, currentIngredients, true);
    }

    @Override
    @Transactional
    public ResponseRecipeDto addRecipe(Long userId, RequestRecipeAddDto addDto) {

        if (addDto.ingredients() == null || addDto.ingredients().isEmpty())
            throw new EntityEmptyException("You cannot create recipe without ingredients");

        RecipeEntity recipe = RecipeEntity.builder()
                .title(addDto.title())
                .creatorId(userId)
                .description(addDto.description())
                .dietTypes(addDto.dietTypes())
                .dishTastes(addDto.dishTastes())
                .dishTypes(addDto.dishTypes())
                .videoUrl(addDto.videoUrl())
                .previewUrl(addDto.previewUrl())
                .build();
        RecipeEntity addedRecipe = recipeRepository.save(recipe);

        List<Long> ingredientsIds = addDto.ingredients().stream().map(
                RecipeIngredientDto::ingredientId).toList();

        IngredientResponseAllExist response =
                grpcToIngredientService.getIsIngredientsAllExist(ingredientsIds);

        if (!response.getExists())
            throw new EntityEmptyException("Some ingredients from the list do not exist");

        List<RecipeIngredientEntity> ingredients = addDto.ingredients().stream().map(
                dto -> RecipeIngredientEntity.builder()
                        .id(new RecipeIngredientId(addedRecipe.getId(), dto.ingredientId()))
                        .quantity(dto.quantity())
                        .unitOfAccount(dto.unitOfAccount())
                        .build()
        ).toList();
        recipeIngredientRepository.saveAll(ingredients);

        addOutboxEvent(addedRecipe.getId(), "RECIPE", "RECIPE_ADDED");

        List<ResponseRecipeIngredientDto> addedIngredients = getIngredients(addedRecipe.getId());
        return mapper.toResponseDto(addedRecipe, addedIngredients, true);
    }

    @Override
    @Transactional
    public void removeRecipe(Long userId, Long recipeId) {
        RecipeEntity recipe = recipeRepository.findByIdAndStatusNot(recipeId, RecipeStatus.REMOVED)
                .orElseThrow(() -> new RecipeNotFoundException("Recipe with id = " + recipeId + " not found"));
        if (!recipe.getCreatorId().equals(userId))
            throw new AccessDeniedException("You are not have permission to remove someone else's recipe");
        recipe.setStatus(RecipeStatus.REMOVED);
        recipeRepository.save(recipe);

        addOutboxEvent(recipeId, "RECIPE", "RECIPE_REMOVED");
    }

    @Override
    @Transactional
    public void banRecipe(Long recipeId) {
        RecipeEntity recipe = recipeRepository.findByIdAndStatusNot(recipeId, RecipeStatus.REMOVED)
                .orElseThrow(() -> new RecipeNotFoundException("Recipe with id = " + recipeId + " not found"));
        if (recipe.getStatus().equals(RecipeStatus.BANNED))
            throw new RoleAlreadyAssignedException("Recipe with id = " + recipeId + " already banned");
        recipe.setStatus(RecipeStatus.BANNED);
        recipeRepository.save(recipe);
    }

    @Override
    @Transactional
    public void unbanRecipe(Long recipeId) {
        RecipeEntity recipe = recipeRepository.findByIdAndStatusNot(recipeId, RecipeStatus.REMOVED)
                .orElseThrow(() -> new RecipeNotFoundException("Recipe with id = " + recipeId + " not found"));
        if (!recipe.getStatus().equals(RecipeStatus.BANNED))
            throw new RoleAlreadyAssignedException("Recipe with id = " + recipeId + " hasn't banned yet");
        recipe.setStatus(RecipeStatus.ALLOWED);
        recipeRepository.save(recipe);
    }


    @Override
    @Transactional
    public void removeRecipesWithIngredient(Long ingredientId) {
        Set<Long> recipeIds = recipeIngredientRepository
                .findRecipeIdsByIngredientId(ingredientId);
        if (recipeIds.isEmpty())
            return;
        recipeRepository.updateRecipesStatus(recipeIds, RecipeStatus.REMOVED);

        for (Long recipeId : recipeIds)
            addOutboxEvent(recipeId, "RECIPE", "RECIPE_REMOVED");
    }

    @Transactional
    @Override
    public void addToCommentsCount(Long recipeId) {
        recipeRepository.addToCommentsCount(recipeId);
    }

    @Transactional
    @Override
    public void removeFromCommentsCount(Long recipeId, Long count) {
        recipeRepository.removeFromCommentsCount(recipeId, count);
    }

    private void addOutboxEvent(Long aggregateId, String aggregateType, String eventType) {
        OutboxEvent event = new OutboxEvent();
        event.setAggregateType(aggregateType);
        event.setAggregateId(aggregateId);
        event.setEventType(eventType);
        outboxEventRepository.save(event);
    }
}
