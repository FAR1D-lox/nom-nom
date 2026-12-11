package com.nomnom.proposal_service.exception;

public class ProposalNotFoundException extends RuntimeException {

    public ProposalNotFoundException(String message) {
        super(message);
    }
}
