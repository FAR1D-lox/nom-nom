package com.nomnom.proposal_service.controller;

import com.nomnom.proposal_service.enums.ProposalStatus;
import com.nomnom.proposal_service.mapper.RequestAddProposalDto;
import com.nomnom.proposal_service.mapper.ResponseListProposalDto;
import com.nomnom.proposal_service.mapper.ResponseProposalDto;
import com.nomnom.proposal_service.service.ProposalService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/proposals")
public class ProposalController {

    private final ProposalService service;

    @GetMapping("/all")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    public List<ResponseListProposalDto> showProposals(
            @RequestParam(required = false) Long cursor,
            @RequestParam(defaultValue = "40") int size,
            @RequestParam(required = false) Set<ProposalStatus> filter
            ) {
        log.info("Called 'showProposals'");
        return service.getProposalList(cursor, size, filter);
    }

    @GetMapping("/{proposalId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    public ResponseProposalDto showProposal(
            @PathVariable("proposalId") Long proposalId
    ) {
        log.info("Called 'showProposal'");
        return service.getProposal(proposalId);
    }

    @PostMapping("/add")
    @PreAuthorize("isAuthenticated() and !hasAnyRole('BANNED', 'REMOVED')")
    public ResponseProposalDto addProposal(
            @RequestBody RequestAddProposalDto addDto,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        log.info("Called 'addProposal'");
        Long userId = Long.parseLong(userDetails.getUsername());
        return service.addProposal(userId, addDto);
    }

    @PatchMapping("/{proposalId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    public void editProposalStatus(
            @PathVariable("proposalId") Long proposalId,
            @RequestBody ProposalStatus status
    ) {
        log.info("Called 'editProposalStatus'");
        service.editProposalStatus(proposalId, status);
    }
}
