package com.nomnom.ingredient_service.grpc;

import com.nomnom.ingredient.grpc.*;
import com.nomnom.ingredient_service.entity.IngredientEntity;
import com.nomnom.ingredient_service.repository.IngredientRepository;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import net.devh.boot.grpc.server.service.GrpcService;
import org.springframework.data.domain.PageRequest;

import java.util.List;

@GrpcService
@RequiredArgsConstructor
public class IngredientGrpcService extends IngredientServiceGrpc.IngredientServiceImplBase {

    private final IngredientRepository repository;

    @Override
    public void searchIngredientsByTitle(
            SearchIngredientsByTitleRequest request,
            StreamObserver<SearchIngredientsByTitleResponse> responseObserver
    ) {
        String title = request.getTitle().strip();
        int page = request.getPage();
        int size = request.getSize();
        if (title.isBlank() || title.length() > 255 || size < 1 || size > 100
                || page < 0 || (long) page * size + size > 10_000) {
            responseObserver.onError(Status.INVALID_ARGUMENT.withDescription("Invalid ingredient search").asRuntimeException());
            return;
        }

        List<IngredientSearchResult> ingredients = repository
                .findByTitleContainingIgnoreCaseOrderByTitleAscIdAsc(title, PageRequest.of(page, size))
                .stream().map(this::toIngredientSearchResult).toList();
        SearchIngredientsByTitleResponse response = SearchIngredientsByTitleResponse.newBuilder()
                .addAllIngredients(ingredients)
                .build();
        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    private IngredientSearchResult toIngredientSearchResult(IngredientEntity ingredient) {
        IngredientSearchResult.Builder builder = IngredientSearchResult.newBuilder()
                .setId(ingredient.getId())
                .setTitle(ingredient.getTitle())
                .setCreatedAt(ingredient.getCreatedAt().toString())
                .setUpdatedAt(ingredient.getUpdatedAt().toString());
        if (ingredient.getDescription() != null) {
            builder.setDescription(ingredient.getDescription());
        }
        if (ingredient.getPreviewUrl() != null) {
            builder.setPreviewUrl(ingredient.getPreviewUrl());
        }
        return builder.build();
    }

    @Override
    public void getIngredientsById(IngredientsAllRequestTitle request, StreamObserver<IngredientsAllResponseTitle> responseObserver) {
        List<Long> ids = request.getIdsList();

        List<IngredientInfo> ingredientsIdTitle = repository.findTitlesByIds(ids)
                .stream()
                .map(x -> IngredientInfo.newBuilder().setId(x.id()).setTitle(x.title()).build())
                .toList();

        IngredientsAllResponseTitle response = IngredientsAllResponseTitle.newBuilder()
                .addAllIngredientsIdTitle(ingredientsIdTitle)
                .build();

        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    @Override
    public void getIsIngredientsAllExist(IngredientRequestCheckAllExist request, StreamObserver<IngredientResponseAllExist> responseObserver) {
        List<Long> ids = request.getIdsList().stream().distinct().toList();
        boolean isAllExist = ids.isEmpty() || repository.countByIdIn(ids) == ids.size();

        IngredientResponseAllExist response = IngredientResponseAllExist.newBuilder()
                .setExists(isAllExist)
                .build();

        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

}
