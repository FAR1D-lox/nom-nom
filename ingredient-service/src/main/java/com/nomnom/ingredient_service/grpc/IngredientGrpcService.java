package com.nomnom.ingredient_service.grpc;

import com.nomnom.ingredient.grpc.*;
import com.nomnom.ingredient_service.repository.IngredientRepository;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import net.devh.boot.grpc.server.service.GrpcService;

import java.util.List;

@GrpcService
@RequiredArgsConstructor
public class IngredientGrpcService extends IngredientServiceGrpc.IngredientServiceImplBase {

    private final IngredientRepository repository;

    @Override
    public void getIngredientById(IngredientRequestTitle request, StreamObserver<IngredientResponseTitle> responseObserver) {
        IngredientResponseTitle response = IngredientResponseTitle.newBuilder()
                .setId(request.getId())
                .setName("Томат")
                .build();

        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    @Override
    public void getIsIngredientsAllExist(IngredientRequestCheckAllExist request, StreamObserver<IngredientResponseAllExist> responseObserver) {
        List<Long> ids = request.getIdsList();
        Long countIngredients = repository.countByIdIn(ids);
        boolean isAllExist = countIngredients == ids.size();

        IngredientResponseAllExist response = IngredientResponseAllExist.newBuilder()
                .setExists(isAllExist)
                .build();

        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

}
