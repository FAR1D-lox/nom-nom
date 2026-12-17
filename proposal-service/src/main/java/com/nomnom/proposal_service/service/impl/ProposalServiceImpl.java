package com.nomnom.proposal_service.service.impl;

import com.nomnom.proposal_service.entity.ProposalEntity;
import com.nomnom.proposal_service.enums.ProposalStatus;
import com.nomnom.proposal_service.exception.InvalidProposalException;
import com.nomnom.proposal_service.exception.InvalidProposalPageSizeException;
import com.nomnom.proposal_service.exception.ProposalNotFoundException;
import com.nomnom.proposal_service.mapper.ProposalMapper;
import com.nomnom.proposal_service.mapper.RequestAddProposalDto;
import com.nomnom.proposal_service.mapper.ResponseListProposalDto;
import com.nomnom.proposal_service.mapper.ResponseProposalDto;
import com.nomnom.proposal_service.repository.ProposalRepository;
import com.nomnom.proposal_service.service.ProposalService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ProposalServiceImpl implements ProposalService {

    private static final int MIN_PAGE_SIZE = 1;
    private static final int MAX_PAGE_SIZE = 100;

    private final ProposalRepository proposalRepository;
    private final ProposalMapper proposalMapper;

    @Override
    @Transactional(readOnly = true)
    public List<ResponseListProposalDto> getProposalList(Long cursor, int size, Set<ProposalStatus> filter) {
        if (size < MIN_PAGE_SIZE || size > MAX_PAGE_SIZE) {
            throw new InvalidProposalPageSizeException(
                    "Size must be between " + MIN_PAGE_SIZE + " and " + MAX_PAGE_SIZE);
        }

        PageRequest page = PageRequest.ofSize(size);
        List<ProposalEntity> proposals;
        if (filter == null || filter.isEmpty()) {
            proposals = cursor == null
                    ? proposalRepository.findAllByOrderByIdAsc(page)
                    : proposalRepository.findByIdGreaterThanOrderByIdAsc(cursor, page);
        } else {
            proposals = cursor == null
                    ? proposalRepository.findByStatusInOrderByIdAsc(filter, page)
                    : proposalRepository.findByStatusInAndIdGreaterThanOrderByIdAsc(filter, cursor, page);
        }

        return proposals.stream().map(proposalMapper::fromEntityToListResponseDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseProposalDto getProposal(Long proposalId) {
        return proposalMapper.fromEntityToResponseDto(findProposal(proposalId));
    }

    @Override
    @Transactional
    public ResponseProposalDto addProposal(Long userId, RequestAddProposalDto addDto) {
        if (addDto == null || addDto.title() == null || addDto.title().isBlank()
                || addDto.description() == null || addDto.description().isBlank()) {
            throw new InvalidProposalException("Title and description are required");
        }

        ProposalEntity proposal = proposalMapper.fromAddDtoToEntity(addDto);
        proposal.setUserId(userId);
        proposal.setStatus(ProposalStatus.PENDING);
        return proposalMapper.fromEntityToResponseDto(proposalRepository.save(proposal));
    }

    @Override
    @Transactional
    public void editProposalStatus(Long proposalId, ProposalStatus newStatus) {
        if (newStatus == null) {
            throw new InvalidProposalException("Status is required");
        }

        findProposal(proposalId).setStatus(newStatus);
    }

    private ProposalEntity findProposal(Long proposalId) {
        return proposalRepository.findById(proposalId)
                .orElseThrow(() -> new ProposalNotFoundException("Proposal with id = " + proposalId + " not found"));
    }
}
