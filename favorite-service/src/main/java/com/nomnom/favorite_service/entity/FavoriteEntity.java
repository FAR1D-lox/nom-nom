package com.nomnom.favorite_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "favorites")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class FavoriteEntity {

    @EmbeddedId
    private FavoriteEntityId id;

    @Setter
    @Column(name = "recipe_title")
    private String recipeTitle;

    @Setter
    @Column(name = "preview_url")
    private String previewUrl;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "recipe_removed", nullable = false, columnDefinition = "boolean default false")
    private boolean recipeRemoved;

    @Column(name = "user_removed", nullable = false, columnDefinition = "boolean default false")
    private boolean userRemoved;
}
