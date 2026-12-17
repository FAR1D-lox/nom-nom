package com.nomnom.ingredient_service;

import com.nomnom.IngredientRemovedEvent;
import com.nomnom.ingredient_service.entity.IngredientEntity;
import com.nomnom.ingredient_service.entity.OutboxEvent;
import com.nomnom.ingredient_service.repository.OutboxEventRepository;
import com.nomnom.ingredient_service.mapper.IngredientMapper;
import com.nomnom.ingredient_service.mapper.RequestAddIngredientDto;
import com.nomnom.ingredient_service.mapper.RequestEditIngredientDto;
import com.nomnom.ingredient_service.mapper.ResponseIngredientDto;
import com.nomnom.ingredient_service.repository.IngredientRepository;
import com.nomnom.ingredient_service.service.impl.IngredientServiceImpl;
import jakarta.persistence.EntityExistsException;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Spy;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class IngredientServiceTest {

    @Mock
    private IngredientRepository repository;

    @Mock
    private IngredientMapper mapper;

    @Mock
    private OutboxEventRepository outbox;

    @Spy
    private ObjectMapper objectMapper = JsonMapper.builder().build();

    @InjectMocks
    private IngredientServiceImpl service;

    private IngredientEntity ingredient;

    private RequestAddIngredientDto addDto;

    private RequestEditIngredientDto editDto;

    private ResponseIngredientDto responseDto;

    @BeforeEach
    void setUp() {
        Instant now = Instant.now();
        addDto = new RequestAddIngredientDto(
                "eda",
                "da",
                "http://eda"
        );
        editDto = new RequestEditIngredientDto(
                "drugaya eda",
                "net",
                "http://new-eda"
        );
        responseDto = new ResponseIngredientDto(
                1L,
                now,
                now,
                "eda",
                "da",
                "http://eda"
        );
        ingredient = IngredientEntity.builder()
                .id(1L)
                .title("eda")
                .description("da")
                .previewUrl("http://eda")
                .build();
    }

    @Test
    void getIngredient_ShouldReturnResponseDto_WhenIngredientExists() {
        when(repository.findById(1L)).thenReturn(Optional.of(ingredient));
        when(mapper.toResponseIngredientDto(ingredient)).thenReturn(responseDto);

        ResponseIngredientDto result = service.getIngredient(1L);

        assertNotNull(result);
        assertEquals(responseDto, result);
        verify(repository).findById(1L);
        verify(mapper).toResponseIngredientDto(ingredient);
    }

    @Test
    void getIngredient_ShouldThrowEntityNotFoundException_WhenIngredientNotExists() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.getIngredient(99L));
        verify(repository).findById(99L);
        verifyNoInteractions(mapper);
    }




    @Test
    void editIngredient_ShouldReturnResponseDto_WhenIngredientExists() {
        when(repository.findById(1L)).thenReturn(Optional.of(ingredient));
        when(mapper.updateEntityFromDto(editDto, ingredient)).thenReturn(ingredient);
        when(repository.saveAndFlush(ingredient)).thenReturn(ingredient);
        when(mapper.toResponseIngredientDto(ingredient)).thenReturn(responseDto);

        ResponseIngredientDto result = service.editIngredient(1L, editDto);

        assertNotNull(result);
        assertEquals(responseDto, result);
        verify(repository).findById(1L);
        verify(mapper).updateEntityFromDto(editDto, ingredient);
        verify(repository).saveAndFlush(ingredient);
        verify(mapper).toResponseIngredientDto(ingredient);
    }

    @Test
    void editIngredient_ShouldThrowEntityNotFoundException_WhenIngredientNotExists() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.editIngredient(99L, editDto));

        verify(repository).findById(99L);
        verify(mapper, never()).updateEntityFromDto(any(), any());
        verify(repository, never()).saveAndFlush(any());
    }




    @Test
    void addIngredient_ShouldReturnResponseDto_WhenIngredientDoesNotExist() {
        when(repository.existsByTitle(addDto.title())).thenReturn(false);
        when(repository.saveAndFlush(any(IngredientEntity.class))).thenReturn(ingredient);
        when(mapper.toResponseIngredientDto(ingredient)).thenReturn(responseDto);

        ResponseIngredientDto result = service.addIngredient(addDto);

        assertNotNull(result);
        assertEquals(responseDto, result);
        verify(repository).existsByTitle(addDto.title());
        verify(repository).saveAndFlush(any(IngredientEntity.class));
        verify(mapper).toResponseIngredientDto(ingredient);
    }

    @Test
    void addIngredient_ShouldThrowEntityExistsException_WhenTitleAlreadyExists() {
        when(repository.existsByTitle(addDto.title())).thenReturn(true);

        assertThrows(EntityExistsException.class, () -> service.addIngredient(addDto));

        verify(repository).existsByTitle(addDto.title());
        verify(repository, never()).saveAndFlush(any());
        verifyNoInteractions(mapper);
    }

    @Test
    void removeIngredient_ShouldMarkIngredientAndQueueRemovalEvent() {
        when(repository.markRemoved(eq(1L), any(Instant.class))).thenReturn(1);

        service.removeIngredient(1L);

        ArgumentCaptor<OutboxEvent> event = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outbox).save(event.capture());
        assertEquals(1L, event.getValue().getAggregateId());
        assertEquals(OutboxEvent.INGREDIENT_REMOVED, event.getValue().getEventType());
        assertEquals(new IngredientRemovedEvent(1L),
                objectMapper.readValue(event.getValue().getPayload(), IngredientRemovedEvent.class));
    }

    @Test
    void removeIngredient_ShouldRejectMissingIngredientWithoutPublishing() {
        when(repository.markRemoved(eq(99L), any(Instant.class))).thenReturn(0);

        assertThrows(EntityNotFoundException.class, () -> service.removeIngredient(99L));

        verifyNoInteractions(outbox);
    }
}
