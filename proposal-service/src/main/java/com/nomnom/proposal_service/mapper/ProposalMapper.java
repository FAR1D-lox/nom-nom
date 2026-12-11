package com.nomnom.proposal_service.mapper;

import com.nomnom.proposal_service.entity.ProposalEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ProposalMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "userId", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "proposedAt", ignore = true)
    ProposalEntity fromAddDtoToEntity(RequestAddProposalDto dto);

    ResponseProposalDto fromEntityToResponseDto(ProposalEntity entity);

    ResponseListProposalDto fromEntityToListResponseDto(ProposalEntity entity);
}
