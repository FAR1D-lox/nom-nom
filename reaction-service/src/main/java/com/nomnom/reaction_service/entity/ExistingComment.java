package com.nomnom.reaction_service.entity;

import org.hibernate.annotations.SQLRestriction;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@SQLRestriction("removed = false")
@Table(name = "existing_comments")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class ExistingComment {

    @Id
    @Column(name = "comment_id", unique = true, nullable = false)
    private Long id;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean removed;

    @Column(name = "recipe_id")
    private Long recipeId;
}
