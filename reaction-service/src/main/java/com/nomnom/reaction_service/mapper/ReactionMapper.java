package com.nomnom.reaction_service.mapper;

import com.nomnom.reaction_service.entity.ReactionEntity;
import com.nomnom.reaction_service.enums.ReactedType;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ReactionMapper {

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "id.userId", source = "myId")
    @Mapping(target = "id.reactedId", source = "reactedId")
    @Mapping(target = "id.type", source = "type")
    @Mapping(target = "reaction", source = "dto.reaction")
    ReactionEntity dtoToEntity(
            Long myId,
            Long reactedId,
            ReactedType type,
            RequestReactionDto dto);
}
