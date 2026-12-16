package com.nomnom.recommendation_service.entity;

import com.nomnom.ReactionType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Entity
@Table(name = "recipe_interactions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecipeInteraction {

    @EmbeddedId
    private Key id;

    @Column(nullable = false)
    private long views;

    @Enumerated(EnumType.STRING)
    private ReactionType reaction;

    @Column(name = "reaction_event_id")
    private Long reactionEventId;

    public double weight() {
        return views + (reaction == ReactionType.LIKE ? 20d : reaction == ReactionType.DISLIKE ? -5d : 0d);
    }

    @Embeddable
    public record Key(
            @Column(name = "user_id") Long userId,
            @Column(name = "recipe_id") Long recipeId
    ) implements Serializable {
    }
}
