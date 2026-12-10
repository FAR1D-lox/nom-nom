package com.nomnom.reaction_service.repository;

public interface RemovedReaction {

    Long getUserId();

    Long getTargetId();

    String getTargetType();

    String getReaction();
}
