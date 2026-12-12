package com.nomnom.favorite_service.mapper;

import com.nomnom.favorite_service.entity.FavoriteEntity;
import com.nomnom.favorite_service.entity.FavoriteEntityId;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", imports = FavoriteEntityId.class)
public interface FavoriteMapper {

    @Mapping(target = "recipeTitle", source = "title")
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "recipeRemoved", ignore = true)
    @Mapping(target = "userRemoved", ignore = true)
    @Mapping(
            target = "id",
            expression = "java(new FavoriteEntityId(userId, dto.recipeId()))"
    )
    FavoriteEntity toEntity(RequestAddFavoriteDto dto, String title, String previewUrl, Long userId);

    @Mapping(target = "recipeId", source = "id.recipeId")
    ResponseListFavoriteDto fromEntityToListResponseDto(FavoriteEntity entity);


}
