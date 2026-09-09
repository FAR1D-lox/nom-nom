package com.nomnom.recipe_service.entity;

import com.nomnom.recipe_service.enums.UnitOfAccount;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.*;

@Entity
@Table(name = "recipes_ingredients")
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RecipeIngredientEntity {

    @EmbeddedId
    @Column(name = "id")
    private RecipeIngredientId id;

    @Column(name = "quantity", nullable = false)
    private Double quantity;

    @Column(name = "unit_of_account", nullable = false)
    private UnitOfAccount unitOfAccount;

}
