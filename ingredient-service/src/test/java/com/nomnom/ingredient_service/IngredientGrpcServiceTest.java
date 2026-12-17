package com.nomnom.ingredient_service;

import com.nomnom.ingredient.grpc.IngredientRequestCheckAllExist;
import com.nomnom.ingredient.grpc.IngredientResponseAllExist;
import com.nomnom.ingredient.grpc.IngredientSearchResult;
import com.nomnom.ingredient.grpc.SearchIngredientsByTitleRequest;
import com.nomnom.ingredient.grpc.SearchIngredientsByTitleResponse;
import com.nomnom.ingredient_service.entity.IngredientEntity;
import com.nomnom.ingredient_service.grpc.IngredientGrpcService;
import com.nomnom.ingredient_service.repository.IngredientRepository;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IngredientGrpcServiceTest {

    @Mock
    private IngredientRepository repository;

    @Mock
    private StreamObserver<IngredientResponseAllExist> observer;

    @Mock
    private StreamObserver<SearchIngredientsByTitleResponse> searchObserver;

    @InjectMocks
    private IngredientGrpcService service;

    @Test
    void searchesByTitleAndReturnsIngredientDetails() {
        Instant now = Instant.parse("2026-01-01T10:00:00Z");
        IngredientEntity ingredient = IngredientEntity.builder()
                .id(7L).title("Oat milk").createdAt(now).updatedAt(now).build();
        when(repository.findByTitleContainingIgnoreCaseOrderByTitleAscIdAsc("milk", PageRequest.of(1, 5)))
                .thenReturn(List.of(ingredient));

        SearchIngredientsByTitleRequest request = SearchIngredientsByTitleRequest.newBuilder()
                .setTitle(" milk ").setPage(1).setSize(5).build();
        service.searchIngredientsByTitle(request, searchObserver);

        verify(searchObserver).onNext(SearchIngredientsByTitleResponse.newBuilder()
                .addIngredients(IngredientSearchResult.newBuilder().setId(7L).setTitle("Oat milk")
                        .setCreatedAt(now.toString()).setUpdatedAt(now.toString()))
                .build());
        verify(searchObserver).onCompleted();
    }

    @Test
    void checksEachIngredientIdOnce() {
        when(repository.countByIdIn(List.of(5L, 7L))).thenReturn(2L);
        var request = IngredientRequestCheckAllExist.newBuilder().addAllIds(List.of(5L, 7L, 5L)).build();

        service.getIsIngredientsAllExist(request, observer);

        verify(observer).onNext(IngredientResponseAllExist.newBuilder().setExists(true).build());
        verify(observer).onCompleted();
    }

    @Test
    void acceptsAnEmptyListWithoutQueryingTheRepository() {
        service.getIsIngredientsAllExist(IngredientRequestCheckAllExist.getDefaultInstance(), observer);

        verifyNoInteractions(repository);
        verify(observer).onNext(IngredientResponseAllExist.newBuilder().setExists(true).build());
        verify(observer).onCompleted();
    }
}
