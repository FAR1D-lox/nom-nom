package com.nomnom.recommendation_service.mapper;

import com.nomnom.recipe.grpc.RecipeSummary;
import com.nomnom.recommendation_service.entity.CatalogRecipe;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.time.Instant;

@Mapper(componentModel = "spring", imports = Instant.class)
public interface RecommendationMapper {

    @Mapping(target = "id", source = "recipeId")
    @Mapping(target = "previewUrl", expression = "java(summary.hasPreviewUrl() ? summary.getPreviewUrl() : null)")
    @Mapping(target = "createdAt", expression = "java(Instant.parse(summary.getCreatedAt()))")
    ResponseRecipeListDto toResponseDto(RecipeSummary summary);

    @Mapping(target = "id", source = "summary.recipeId")
    @Mapping(target = "eventId", source = "eventId")
    @Mapping(target = "visible", constant = "true")
    @Mapping(target = "createdAt", expression = "java(Instant.parse(summary.getCreatedAt()))")
    @Mapping(target = "authorId", source = "summary.creatorId")
    @Mapping(target = "dishTypes", source = "summary.dishTypesList")
    @Mapping(target = "dietTypes", source = "summary.dietTypesList")
    @Mapping(target = "dishTastes", source = "summary.dishTastesList")
    CatalogRecipe toCatalogRecipe(RecipeSummary summary, long eventId);
}
