package com.nomnom.view_history_service.mapper;

import com.nomnom.view_history_service.repository.ViewHistoryRepository.ViewRow;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ViewHistoryMapper {

    @Mapping(target = "id", source = "eventId")
    @Mapping(target = "recipeId", source = "id.recipeId")
    ResponseViewHistoryDto toResponseDto(ViewRow row);
}
