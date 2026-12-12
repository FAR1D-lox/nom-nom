package com.nomnom.favorite_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;

@Embeddable
public record FavoriteEntityId(

        @Column(name = "user_id")
        Long userId,

        @Column(name = "recipe_id")
        Long recipeId
) implements Serializable {
}
