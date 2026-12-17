package com.nomnom.view_history_service.grpc;

import com.nomnom.recipe.grpc.GetRecipesByIdsRequest;
import com.nomnom.recipe.grpc.RecipeServiceGrpc;
import com.nomnom.recipe.grpc.RecipeSummary;
import io.grpc.StatusRuntimeException;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Component
@Slf4j
public class RecipeClient {

    @GrpcClient("recipe-service")
    private RecipeServiceGrpc.RecipeServiceBlockingStub recipes;

    public Map<Long, String> getTitles(List<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        try {
            return recipes.withDeadlineAfter(2, TimeUnit.SECONDS)
                    .getRecipeSummaries(GetRecipesByIdsRequest.newBuilder().addAllRecipeIds(ids).build())
                    .getRecipesList().stream()
                    .collect(Collectors.toMap(RecipeSummary::getRecipeId, RecipeSummary::getTitle));
        } catch (StatusRuntimeException exception) {
            log.warn("Could not retrieve titles for older recipe views: {}", exception.getStatus());
            return Map.of();
        }
    }
}
