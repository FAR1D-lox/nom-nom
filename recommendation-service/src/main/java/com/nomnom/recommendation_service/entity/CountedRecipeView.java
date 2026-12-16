package com.nomnom.recommendation_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDate;

@Entity
@Table(name = "counted_recipe_views")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CountedRecipeView {

    @EmbeddedId
    private Key id;

    @Embeddable
    public record Key(
            @Column(name = "user_id") Long userId,
            @Column(name = "recipe_id") Long recipeId,
            @Column(name = "view_day") LocalDate viewDay
    ) implements Serializable {
    }
}
