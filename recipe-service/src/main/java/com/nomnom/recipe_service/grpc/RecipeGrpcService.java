package com.nomnom.recipe_service.grpc;

import com.nomnom.recipe.grpc.RecipePreview;
import com.nomnom.recipe.grpc.RecipePreviewRequest;
import com.nomnom.recipe.grpc.RecipeServiceGrpc;
import com.nomnom.recipe_service.enums.RecipeStatus;
import com.nomnom.recipe_service.repository.RecipeRepository;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import net.devh.boot.grpc.server.service.GrpcService;

@GrpcService
@RequiredArgsConstructor
public class RecipeGrpcService extends RecipeServiceGrpc.RecipeServiceImplBase {

    private final RecipeRepository repository;

    @Override
    public void getRecipePreview(RecipePreviewRequest request, StreamObserver<RecipePreview> observer) {
        repository.findByIdAndStatus(request.getRecipeId(), RecipeStatus.ALLOWED).ifPresentOrElse(recipe -> {
            RecipePreview.Builder preview = RecipePreview.newBuilder().setTitle(recipe.getTitle());
            if (recipe.getPreviewUrl() != null) {
                preview.setPreviewUrl(recipe.getPreviewUrl());
            }
            observer.onNext(preview.build());
            observer.onCompleted();
        }, () -> observer.onError(Status.NOT_FOUND.withDescription("Recipe is unavailable").asRuntimeException()));
    }
}
