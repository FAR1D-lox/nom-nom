package com.nomnom.proposal_service.mapper;

import com.nomnom.proposal_service.enums.ProposalStatus;
import jakarta.persistence.Column;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

public record ResponseProposalDto(
        Long id,
        Long userId,
        String title,
        String description,
        ProposalStatus status,
        Instant proposedAt
) {
}
