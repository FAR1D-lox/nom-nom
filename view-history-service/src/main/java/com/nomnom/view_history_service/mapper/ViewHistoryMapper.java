package com.nomnom.view_history_service.mapper;

import com.nomnom.view_history_service.repository.ViewHistoryRepository.ViewRow;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ViewHistoryMapper {

    @Mapping(target = "id", source = "row.eventId")
    @Mapping(target = "recipeId", source = "row.id.recipeId")
    @Mapping(target = "viewedAt", source = "row.viewedAt")
    @Mapping(target = "title", source = "title")
    ResponseViewHistoryDto toResponseDto(ViewRow row, String title);
}
