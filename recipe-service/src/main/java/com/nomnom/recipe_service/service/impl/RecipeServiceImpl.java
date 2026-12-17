package com.nomnom.recipe_service.service.impl;

import com.nomnom.ReactionType;
import com.nomnom.RecipeViewedEvent;
import com.nomnom.NotificationMilestones;
import com.nomnom.ReactionChangedEvent;
import com.nomnom.SoftDeleteSettings;
import com.nomnom.ingredient.grpc.IngredientInfo;
import com.nomnom.ingredient.grpc.IngredientsAllResponseTitle;
import com.nomnom.recipe_service.entity.OutboxEvent;
import com.nomnom.recipe_service.entity.RecipeEntity;
import com.nomnom.recipe_service.entity.RecipeIngredientEntity;
import com.nomnom.recipe_service.entity.RecipeIngredientId;
import com.nomnom.recipe_service.enums.RecipeStatus;
import com.nomnom.recipe_service.exception.EntityEmptyException;
import com.nomnom.recipe_service.exception.RecipeNotFoundException;
import com.nomnom.recipe_service.exception.ResourceBannedException;
import com.nomnom.recipe_service.exception.RoleAlreadyAssignedException;
import com.nomnom.recipe_service.grpc.IngredientClient;
import com.nomnom.recipe_service.mapper.*;
import com.nomnom.recipe_service.repository.OutboxEventRepository;
import com.nomnom.recipe_service.repository.RecipeIngredientRepository;
import com.nomnom.recipe_service.repository.RecipeRepository;
import com.nomnom.recipe_service.repository.RemovedUserRepository;
import com.nomnom.recipe_service.service.RecipeService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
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
    private final RemovedUserRepository removedUserRepository;
    private final ObjectMapper objectMapper;

    @PersistenceContext
    private EntityManager entityManager;


    @Override
    @Transactional
    public ResponseRecipeDto getRecipe(Long recipeId, Long currentUserId, boolean isModerator) {
        if (currentUserId != null) {
            recipeRepository.lockRecipe(recipeId);
        }
        RecipeEntity recipe = recipeRepository.findByIdAndStatusNot(recipeId, RecipeStatus.REMOVED)
                .orElseThrow(() -> new RecipeNotFoundException("Recipe with id = " + recipeId + " not found"));

        log.info("Recipe with id = {} found", recipeId);

        boolean isCreator = currentUserId != null &&
                currentUserId.equals(recipe.getCreatorId());

        if (recipe.getStatus().equals(RecipeStatus.BANNED)) {
            if (!isModerator)
                throw new ResourceBannedException("Recipe with id = " + recipeId + " has banned");
            else {
                List<ResponseRecipeIngredientDto> responseIngredients = getIngredients(recipeId);
                return mapper.toResponseDto(recipe, responseIngredients, isCreator || isModerator);
            }
        }
        List<ResponseRecipeIngredientDto> responseIngredients = getIngredients(recipeId);
        if (currentUserId != null && recipe.getStatus() == RecipeStatus.ALLOWED) {
            Instant viewedAt = Instant.now();
            if (recipeRepository.recordDailyView(recipeId, currentUserId,
                    viewedAt.atOffset(ZoneOffset.UTC).toLocalDate()) == 1) {
                recipeRepository.incrementViews(recipeId);
                entityManager.refresh(recipe);
                OutboxEvent view = new OutboxEvent();
                view.setAggregateType(OutboxEvent.AGGREGATE_TYPE);
                view.setAggregateId(recipeId);
                view.setEventType(OutboxEvent.RECIPE_VIEWED);
                view.setViewerId(currentUserId);
                view.setPayload(objectMapper.writeValueAsString(
                        new RecipeViewedEvent(recipeId, currentUserId, null, viewedAt, recipe.getTitle())));
                outboxEventRepository.save(view);
            }
        }
        return mapper.toResponseDto(recipe, responseIngredients, isCreator);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResponseRecipeListDto> getRecipesByAuthor(Long authorId, Long userId, Long cursor, int size, boolean isModerator) {
        if (size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Size must be between 1 and 100");
        }
        boolean isAuthor = authorId.equals(userId);
        List<RecipeStatus> statuses = isModerator
                ? List.of(RecipeStatus.ALLOWED, RecipeStatus.BANNED)
                : List.of(RecipeStatus.ALLOWED);
        PageRequest page = PageRequest.ofSize(size);
        List<RecipeEntity> recipes = cursor == null
                ? recipeRepository.findByCreatorIdAndStatusInOrderByIdDesc(authorId, statuses, page)
                : recipeRepository.findByCreatorIdAndStatusInAndIdLessThanOrderByIdDesc(authorId, statuses, cursor, page);
        return recipes.stream().map(recipe -> mapper.toListResponseDto(recipe, isAuthor || isModerator)).toList();
    }

    private List<ResponseRecipeIngredientDto> getIngredients(Long recipeId) {
        List<RecipeIngredientEntity> ingredients = recipeIngredientRepository.findAllByRecipeId(recipeId);
        if (ingredients.isEmpty())
            return List.of();

        List<Long> ingredientsIds = ingredients.stream().map(x -> x.getId().getIngredientId()).toList();
        Map<Long, IngredientInfo> ingredientInfo =
                indexIngredientInfo(grpcToIngredientService.getIngredientById(ingredientsIds));
        return toResponseIngredients(recipeId, ingredients, ingredientInfo);
    }

    private Map<Long, IngredientInfo> indexIngredientInfo(IngredientsAllResponseTitle ingredients) {
        return ingredients.getIngredientsIdTitleList()
                .stream().collect(Collectors.toMap(IngredientInfo::getId, Function.identity()));
    }

    private List<ResponseRecipeIngredientDto> toResponseIngredients(
            Long recipeId, List<RecipeIngredientEntity> ingredients, Map<Long, IngredientInfo> ingredientsMap) {
        return ingredients.stream().map(
                ing -> {
                    IngredientInfo info = ingredientsMap.get(
                            ing.getId().getIngredientId()
                    );
                    if (info == null) {
                        throw new RecipeNotFoundException("Recipe with id = " + recipeId + " has an unavailable ingredient");
                    }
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
    public ResponseRecipeDto editRecipe(Long userId, Long recipeId, RequestRecipeEditDto editDto, boolean isModerator) {
        requireActiveUser(userId);
        if (editDto.title() != null && editDto.title().isBlank()) {
            throw new EntityEmptyException("Recipe title cannot be blank");
        }
        if (editDto.description() != null && editDto.description().isBlank()) {
            throw new EntityEmptyException("Recipe description cannot be blank");
        }
        if (editDto.ingredients() != null) {
            lockIngredients(editDto.ingredients());
        }
        recipeRepository.lockRecipe(recipeId);
        RecipeEntity recipe = recipeRepository.findByIdAndStatusNot(recipeId, RecipeStatus.REMOVED)
                .orElseThrow(() -> new RecipeNotFoundException("Recipe with id = " + recipeId + " not found"));
        if (!recipe.getCreatorId().equals(userId))
            throw new AccessDeniedException("You are not have permission to edit someone else's recipe");
        if (recipe.getStatus() == RecipeStatus.BANNED && !isModerator)
            throw new ResourceBannedException("Recipe with id = " + recipeId + " has banned");
        mapper.updateEntityFromDto(editDto, recipe);
        RecipeEntity updatedRecipe = recipeRepository.saveAndFlush(recipe);

        if (editDto.ingredients() != null && !editDto.ingredients().isEmpty()) {
            validateIngredients(editDto.ingredients());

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
        addOutboxEvent(recipeId, OutboxEvent.RECIPE_SEARCH_CHANGED);
        return mapper.toResponseDto(updatedRecipe, currentIngredients, true);
    }

    @Override
    @Transactional
    public ResponseRecipeDto addRecipe(Long userId, RequestRecipeAddDto addDto) {
        requireActiveUser(userId);

        if (addDto.ingredients() == null || addDto.ingredients().isEmpty())
            throw new EntityEmptyException("You cannot create recipe without ingredients");

        lockIngredients(addDto.ingredients());
        List<Long> ingredientIds = uniqueIngredientIds(addDto.ingredients());
        Map<Long, IngredientInfo> ingredientInfo =
                indexIngredientInfo(grpcToIngredientService.getIngredientsForCreation(ingredientIds));
        if (!ingredientInfo.keySet().containsAll(ingredientIds)) {
            throw new EntityEmptyException("Some ingredients from the list do not exist");
        }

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

        List<RecipeIngredientEntity> ingredients = addDto.ingredients().stream().map(
                dto -> RecipeIngredientEntity.builder()
                        .id(new RecipeIngredientId(addedRecipe.getId(), dto.ingredientId()))
                        .quantity(dto.quantity())
                        .unitOfAccount(dto.unitOfAccount())
                        .build()
        ).toList();
        recipeIngredientRepository.saveAll(ingredients);

        addRecipeLifecycleEvent(addedRecipe.getId(), OutboxEvent.RECIPE_ADDED);

        List<ResponseRecipeIngredientDto> addedIngredients =
                toResponseIngredients(addedRecipe.getId(), ingredients, ingredientInfo);
        return mapper.toResponseDto(addedRecipe, addedIngredients, true);
    }

    @Override
    @Transactional
    public void removeRecipe(Long userId, Long recipeId) {
        recipeRepository.lockRecipe(recipeId);
        RecipeEntity recipe = recipeRepository.findByIdAndStatusNot(recipeId, RecipeStatus.REMOVED)
                .orElseThrow(() -> new RecipeNotFoundException("Recipe with id = " + recipeId + " not found"));
        if (!recipe.getCreatorId().equals(userId))
            throw new AccessDeniedException("You are not have permission to remove someone else's recipe");
        recipeRepository.markManuallyRemoved(recipeId);
        markRecipesRemoved(List.of(recipeId), Instant.now().plus(SoftDeleteSettings.RETENTION_PERIOD));
    }

    @Override
    @Transactional
    public void banRecipe(Long recipeId) {
        recipeRepository.lockRecipe(recipeId);
        RecipeEntity recipe = recipeRepository.findByIdAndStatusNot(recipeId, RecipeStatus.REMOVED)
                .orElseThrow(() -> new RecipeNotFoundException("Recipe with id = " + recipeId + " not found"));
        if (recipe.getStatus().equals(RecipeStatus.BANNED))
            throw new RoleAlreadyAssignedException("Recipe with id = " + recipeId + " already banned");
        recipe.setStatus(RecipeStatus.BANNED);
        recipeRepository.save(recipe);

        addRecipeLifecycleEvent(recipeId, OutboxEvent.RECIPE_BANNED);
    }

    @Override
    @Transactional
    public void unbanRecipe(Long recipeId) {
        recipeRepository.lockRecipe(recipeId);
        RecipeEntity recipe = recipeRepository.findByIdAndStatusNot(recipeId, RecipeStatus.REMOVED)
                .orElseThrow(() -> new RecipeNotFoundException("Recipe with id = " + recipeId + " not found"));
        if (!recipe.getStatus().equals(RecipeStatus.BANNED))
            throw new RoleAlreadyAssignedException("Recipe with id = " + recipeId + " hasn't banned yet");
        recipe.setStatus(RecipeStatus.ALLOWED);
        recipeRepository.save(recipe);

        addRecipeLifecycleEvent(recipeId, OutboxEvent.RECIPE_UNBANNED);
    }


    @Override
    @Transactional
    public void removeRecipesWithIngredient(Long ingredientId) {
        recipeRepository.lockIngredient(ingredientId);
        recipeRepository.rememberRemovedIngredient(ingredientId);
        List<Long> recipeIds = recipeIngredientRepository.findRecipeIdsByIngredientId(ingredientId);
        recipeIds.forEach(id -> recipeRepository.lockRecipe(id));
        markRecipesRemoved(recipeIngredientRepository.findRecipeIdsByIngredientId(ingredientId),
                Instant.now().plus(SoftDeleteSettings.RETENTION_PERIOD));
    }

    @Override
    @Transactional
    public void removeRecipesByUser(Long userId) {
        recipeRepository.lockUser(userId);
        removedUserRepository.markRemoved(userId);
        List<Long> recipeIds = recipeRepository.findIdsByCreatorId(userId);
        recipeIds.forEach(id -> recipeRepository.lockRecipe(id));
        markRecipesRemoved(recipeIds, Instant.now().plus(SoftDeleteSettings.RETENTION_PERIOD));
    }

    private void lockIngredients(List<RecipeIngredientDto> ingredients) {
        ingredients.stream().map(RecipeIngredientDto::ingredientId).distinct().sorted()
                .forEach(id -> recipeRepository.lockIngredient(id));
    }

    private void validateIngredients(List<RecipeIngredientDto> ingredients) {
        List<Long> ids = uniqueIngredientIds(ingredients);
        if (!grpcToIngredientService.getIsIngredientsAllExist(ids).getExists()) {
            throw new EntityEmptyException("Some ingredients from the list do not exist");
        }
    }

    private List<Long> uniqueIngredientIds(List<RecipeIngredientDto> ingredients) {
        List<Long> ids = ingredients.stream().map(RecipeIngredientDto::ingredientId).distinct().toList();
        if (ids.size() != ingredients.size()) {
            throw new EntityEmptyException("Ingredient IDs must be unique");
        }
        return ids;
    }

    private void markRecipesRemoved(List<Long> recipeIds, Instant deadline) {
        if (recipeIds.isEmpty()) {
            return;
        }
        recipeRepository.markRemoved(recipeIds, RecipeStatus.REMOVED.ordinal(), deadline)
                .forEach(id -> addRecipeLifecycleEvent(id, OutboxEvent.RECIPE_REMOVED));
    }

    @Transactional
    @Override
    public void addToCommentsCount(Long recipeId, Long eventId) {
        if (recordCommentEvent(eventId)) {
            recipeRepository.addToCommentsCount(recipeId);
        }
    }

    @Transactional
    @Override
    public void removeFromCommentsCount(Long recipeId, Long count, Long eventId) {
        if (recordCommentEvent(eventId)) {
            recipeRepository.removeFromCommentsCount(recipeId, count);
        }
    }

    private boolean recordCommentEvent(Long eventId) {
        return eventId == null || recipeRepository.recordCommentEvent(eventId) == 1;
    }

    private void addRecipeLifecycleEvent(Long recipeId, String eventType) {
        addOutboxEvent(recipeId, eventType);
        addOutboxEvent(recipeId, OutboxEvent.RECIPE_SEARCH_CHANGED);
    }

    private void addOutboxEvent(Long recipeId, String eventType) {
        OutboxEvent event = new OutboxEvent();
        event.setAggregateType(OutboxEvent.AGGREGATE_TYPE);
        event.setAggregateId(recipeId);
        event.setEventType(eventType);
        outboxEventRepository.save(event);
    }

    private void requireActiveUser(Long userId) {
        recipeRepository.lockUser(userId);
        if (removedUserRepository.existsById(userId)) {
            throw new AccessDeniedException("User with id = " + userId + " has been removed");
        }
    }

    @Override
    @Transactional
    public void updateRecipeReactions(ReactionChangedEvent event) {
        if (event.eventId() == null) {
            throw new IllegalArgumentException("Reaction event ID is required");
        }
        if (recipeRepository.recordReactionEvent(event.eventId()) == 0) {
            return;
        }

        ReactionType previousReaction = event.previousReaction();
        ReactionType currentReaction = event.reaction();
        int likesChange = countChange(ReactionType.LIKE, previousReaction, currentReaction);
        int dislikesChange = countChange(ReactionType.DISLIKE, previousReaction, currentReaction);
        if (likesChange != 0 || dislikesChange != 0) {
            recipeRepository.updateReactionCounts(event.targetId(), likesChange, dislikesChange)
                    .ifPresent(change -> NotificationMilestones.crossed(change.getPreviousCount(), change.getCurrentCount())
                            .forEach(threshold -> outboxEventRepository.enqueueMilestone(event.targetId(),
                                    change.getUserId(), threshold, "Your recipe reached " + threshold + " likes")));
        }
    }

    private int countChange(ReactionType type, ReactionType previousReaction, ReactionType currentReaction) {
        return (currentReaction == type ? 1 : 0) - (previousReaction == type ? 1 : 0);
    }

    @Override
    @Transactional
    public void restoreRecipesByUser(Long userId) {
        recipeRepository.lockUser(userId);
        removedUserRepository.deleteById(userId);
        List<Long> recipeIds = recipeRepository.findRemovedIdsByCreator(userId);
        recipeIds.forEach(recipeRepository::lockRecipe);
        restoreEligibleRecipes(recipeIds);
    }

    @Override
    @Transactional
    public void restoreRecipe(Long recipeId, Long ownerId, Instant requestedAt) {
        recipeRepository.lockRecipe(recipeId);
        Instant eligibleDeadline = requestedAt.plus(SoftDeleteSettings.RETENTION_PERIOD);
        if (recipeRepository.releaseManualRemoval(recipeId, ownerId, eligibleDeadline) != 0) {
            restoreEligibleRecipes(List.of(recipeId));
        }
    }

    private void restoreEligibleRecipes(List<Long> recipeIds) {
        if (!recipeIds.isEmpty()) {
            recipeRepository.restoreEligible(recipeIds)
                    .forEach(id -> addRecipeLifecycleEvent(id, OutboxEvent.RECIPE_RESTORED));
        }
    }
}
