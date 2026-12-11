package com.nomnom.proposal_service.mapper;

import com.nomnom.proposal_service.enums.ProposalStatus;

import java.time.Instant;

public record ResponseListProposalDto(
        Long id,
        String title,
        ProposalStatus status,
        Instant proposedAt
) {
}
