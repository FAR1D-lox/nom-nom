package com.nomnom.ingredient_service.service.impl;

import com.nomnom.IngredientRemovedEvent;
import com.nomnom.SoftDeleteSettings;
import com.nomnom.ingredient_service.entity.IngredientEntity;
import com.nomnom.ingredient_service.entity.OutboxEvent;
import com.nomnom.ingredient_service.exception.IngredientAlreadyExistsException;
import com.nomnom.ingredient_service.exception.IngredientNotFoundException;
import com.nomnom.ingredient_service.mapper.IngredientMapper;
import com.nomnom.ingredient_service.mapper.RequestAddIngredientDto;
import com.nomnom.ingredient_service.mapper.RequestEditIngredientDto;
import com.nomnom.ingredient_service.mapper.ResponseIngredientDto;
import com.nomnom.ingredient_service.repository.IngredientRepository;
import com.nomnom.ingredient_service.repository.OutboxEventRepository;
import com.nomnom.ingredient_service.service.IngredientService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class IngredientServiceImpl implements IngredientService {

    private final IngredientRepository ingredientRepository;
    private final IngredientMapper mapper;
    private final ObjectMapper objectMapper;
    private final OutboxEventRepository outboxEventRepository;

    @Override
    public ResponseIngredientDto getIngredient(Long ingredientId) {
        IngredientEntity ingredient = ingredientRepository.findById(ingredientId)
                .orElseThrow(() -> new IngredientNotFoundException("Ingredient with id = " + ingredientId + " not found"));
        return mapper.toResponseIngredientDto(ingredient);
    }

    @Transactional
    @Override
    public ResponseIngredientDto editIngredient(Long ingredientId, RequestEditIngredientDto editDto) {
        IngredientEntity ingredient = ingredientRepository.findById(ingredientId)
                .orElseThrow(() -> new IngredientNotFoundException("Ingredient with id = " + ingredientId + " not found"));

        if (editDto.title() != null && editDto.title().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingredient title cannot be blank");
        }
        String previewUrl = editDto.previewUrl() == null ? ingredient.getPreviewUrl() : editDto.previewUrl();
        if (previewUrl == null || previewUrl.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingredient preview is required");
        }

        mapper.updateEntityFromDto(editDto, ingredient);
        return mapper.toResponseIngredientDto(ingredientRepository.saveAndFlush(ingredient));
    }

    @Transactional
    @Override
    public ResponseIngredientDto addIngredient(RequestAddIngredientDto addDto) {
        if (ingredientRepository.existsByTitle(addDto.title()))
            throw new IngredientAlreadyExistsException("Ingredient with title " + addDto.title() + " already exists");
        IngredientEntity addedIngredient = IngredientEntity.builder()
                .title(addDto.title())
                .description(addDto.description())
                .previewUrl(addDto.previewUrl())
                .build();
        return mapper.toResponseIngredientDto(ingredientRepository.saveAndFlush(addedIngredient));
    }

    @Transactional
    @Override
    public void removeIngredient(Long ingredientId) {
        Instant removalDeadline = Instant.now().plus(SoftDeleteSettings.RETENTION_PERIOD);
        int markedIngredients = ingredientRepository.markRemoved(ingredientId, removalDeadline);
        if (markedIngredients == 0)
            throw new IngredientNotFoundException("Ingredient with id = " + ingredientId + " not found");

        IngredientRemovedEvent event = new IngredientRemovedEvent(ingredientId);

        OutboxEvent outboxEvent = new OutboxEvent();
        outboxEvent.setAggregateType(OutboxEvent.AGGREGATE_TYPE);
        outboxEvent.setAggregateId(ingredientId);
        outboxEvent.setEventType(OutboxEvent.INGREDIENT_REMOVED);
        outboxEvent.setPayload(objectMapper.writeValueAsString(event));
        outboxEvent.setCreatedAt(Instant.now());

        outboxEventRepository.save(outboxEvent);
    }
}
