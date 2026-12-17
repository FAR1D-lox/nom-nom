package com.nomnom.search_service.mapper;

import com.nomnom.UnitOfAccount;
import com.nomnom.recipe.grpc.RecipeCard;
import com.nomnom.recipe.grpc.RecipeIngredient;
import com.nomnom.recipe.grpc.RecipeUnitOfAccount;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ValueMapping;

@Mapper(componentModel = "spring")
public interface SearchRecipeMapper {

    @Mapping(target = "ingredients", source = "ingredientsList")
    @Mapping(target = "previewUrl", expression = "java(recipe.hasPreviewUrl() ? recipe.getPreviewUrl() : null)")
    @Mapping(target = "banned", expression = "java(recipe.getBanned() ? Boolean.TRUE : null)")
    ResponseSearchRecipeDto toResponseDto(RecipeCard recipe);

    ResponseSearchRecipeIngredientDto toIngredientDto(RecipeIngredient ingredient);

    @ValueMapping(
            source = "RECIPE_UNIT_OF_ACCOUNT_UNSPECIFIED",
            target = MappingConstants.THROW_EXCEPTION
    )
    @ValueMapping(
            source = "UNRECOGNIZED",
            target = MappingConstants.THROW_EXCEPTION
    )
    UnitOfAccount toUnitOfAccount(RecipeUnitOfAccount unitOfAccount);
}
