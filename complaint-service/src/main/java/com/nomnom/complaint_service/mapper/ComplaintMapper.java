package com.nomnom.complaint_service.mapper;

import com.nomnom.complaint_service.entity.ComplaintEntity;
import com.nomnom.complaint_service.repository.ComplaintRepository.ComplaintGroup;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface ComplaintMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "recipeId", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "complainedAt", ignore = true)
    ComplaintEntity fromAddDtoToEntity(RequestAddComplaintDto dto, Long userId);

    @Mapping(target = "recipeId", source = "recipeId")
    ResponseComplaintDto fromEntityToResponseDto(ComplaintEntity entity, List<String> messages, Long countComplaints, Long recipeId);

    ResponseListComplaintDto fromGroupToListResponseDto(ComplaintGroup group);

}
