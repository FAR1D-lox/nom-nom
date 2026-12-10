package com.nomnom.comment_service.entity;

import org.hibernate.annotations.SQLRestriction;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@SQLRestriction("removed = false")
@Table(name = "existing_recipes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ExistingRecipe {

    @Id
    @Column(name = "recipe_id", nullable = false, unique = true)
    private Long id;

    @Column(nullable = false)
    private boolean banned = false;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean removed;
}
