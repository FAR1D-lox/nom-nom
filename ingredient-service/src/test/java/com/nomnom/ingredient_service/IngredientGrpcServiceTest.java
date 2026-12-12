package com.nomnom.ingredient_service;

import com.nomnom.ingredient.grpc.IngredientRequestCheckAllExist;
import com.nomnom.ingredient.grpc.IngredientResponseAllExist;
import com.nomnom.ingredient_service.grpc.IngredientGrpcService;
import com.nomnom.ingredient_service.repository.IngredientRepository;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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

    @InjectMocks
    private IngredientGrpcService service;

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
