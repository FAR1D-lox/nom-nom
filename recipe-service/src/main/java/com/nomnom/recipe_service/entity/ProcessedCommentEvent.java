package com.nomnom.recipe_service.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;


@Entity
@Table(name = "processed_comment_events")
public class ProcessedCommentEvent {

    @Id
    private Long id;
}
