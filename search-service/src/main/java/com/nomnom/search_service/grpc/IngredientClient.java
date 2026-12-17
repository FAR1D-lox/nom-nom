package com.nomnom.search_service.grpc;

import com.nomnom.ingredient.grpc.IngredientSearchResult;
import com.nomnom.ingredient.grpc.IngredientServiceGrpc;
import com.nomnom.ingredient.grpc.SearchIngredientsByTitleRequest;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class IngredientClient {

    @GrpcClient("ingredient-service")
    private IngredientServiceGrpc.IngredientServiceBlockingStub ingredientStub;

    public List<IngredientSearchResult> getIngredientsByTitle(String title, int page, int size) {
        SearchIngredientsByTitleRequest request = SearchIngredientsByTitleRequest.newBuilder()
                .setTitle(title)
                .setPage(page)
                .setSize(size)
                .build();
        return ingredientStub.withDeadlineAfter(2, TimeUnit.SECONDS)
                .searchIngredientsByTitle(request)
                .getIngredientsList();
    }
}
