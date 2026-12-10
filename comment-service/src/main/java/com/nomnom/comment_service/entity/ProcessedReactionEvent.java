package com.nomnom.comment_service.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "processed_reaction_events")
public class ProcessedReactionEvent {

    @Id
    private Long id;
}
