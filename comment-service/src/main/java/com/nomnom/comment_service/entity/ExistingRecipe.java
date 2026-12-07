package com.nomnom.comment_service.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "existing_recipes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ExistingRecipe {

    @Id
    @Column(name = "recipe_id", nullable = false, unique = true)
    private Long id;

}
