package com.nomnom.comment_service.mapper;

import com.nomnom.comment_service.entity.CommentEntity;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface CommentMapper {

    ResponseCommentDto toResponseDto(CommentEntity entity);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "recipeId", source = "recipeId")
    @Mapping(target = "parentId", source = "addDto.parentId")
    @Mapping(target = "message", source = "addDto.message")
    @Mapping(target = "authorId", source = "userId")
    CommentEntity dtoToEntity(RequestAddCommentDto addDto, Long recipeId, Long userId);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "message", source = "editDto.message")
    CommentEntity updateFromEditDto(
            @MappingTarget CommentEntity entity,
            RequestEditCommentDto editDto);


}
