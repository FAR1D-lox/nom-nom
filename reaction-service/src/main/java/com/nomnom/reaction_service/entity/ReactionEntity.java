package com.nomnom.reaction_service.entity;

import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.DynamicUpdate;
import com.nomnom.ReactionType;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@DynamicUpdate
@SQLRestriction("will_removed_at IS NULL")
@Table(name = "reactions", indexes = @Index(name = "idx_reactions_will_removed_at", columnList = "will_removed_at"))
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ReactionEntity {

    @EmbeddedId
    private ReactionId id;

    @Enumerated(EnumType.STRING)
    @Column(name = "reaction", nullable = false)
    private ReactionType reaction;

    @CreationTimestamp
    @Column(name = "reacted_at", nullable = false)
    private Instant reactedAt;

    @Column(name = "will_removed_at", updatable = false)
    private Instant willRemovedAt;

    @Column(name = "recoverable_removal", nullable = false, columnDefinition = "boolean default false")
    private boolean recoverableRemoval;
}
