package com.nomnom.recipe_service.mapper;

import com.nomnom.recipe_service.entity.RecipeEntity;
import com.nomnom.recipe_service.entity.RecipeIngredientEntity;
import org.mapstruct.*;

import java.util.List;

@Mapper(componentModel = "spring")
public interface RecipeMapper {

    @Mapping(
            target = "status",
            expression = "java(includeStatus ? recipe.getStatus() : null)"
    )
    @Mapping(
            target = "ingredients", source = "ingredients"
    )
    ResponseRecipeDto toResponseDto(
            RecipeEntity recipe,
            List<ResponseRecipeIngredientDto> ingredients,
            boolean includeStatus
    );

    @Mapping(target = "status", expression = "java(includeStatus ? recipe.getStatus() : null)")
    ResponseRecipeListDto toListResponseDto(RecipeEntity recipe, boolean includeStatus);

    @Mapping(target = "ingredientId", source = "id.ingredientId")
    RecipeIngredientDto toIngredientDto(RecipeIngredientEntity entity);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    RecipeEntity updateEntityFromDto(RequestRecipeEditDto dto, @MappingTarget RecipeEntity entity);

}
