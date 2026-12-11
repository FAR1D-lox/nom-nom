package com.nomnom.proposal_service.service;

import com.nomnom.proposal_service.enums.ProposalStatus;
import com.nomnom.proposal_service.mapper.RequestAddProposalDto;
import com.nomnom.proposal_service.mapper.ResponseListProposalDto;
import com.nomnom.proposal_service.mapper.ResponseProposalDto;

import java.util.List;
import java.util.Set;

public interface ProposalService {

    List<ResponseListProposalDto> getProposalList(Long cursor, int size, Set<ProposalStatus> filter);

    ResponseProposalDto getProposal(Long proposalId);

    ResponseProposalDto addProposal(Long userId, RequestAddProposalDto addDto);

    void editProposalStatus(Long proposalId, ProposalStatus newStatus);

}
