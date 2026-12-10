package com.nomnom.recipe_service.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "removed_ingredients")
public class RemovedIngredient {
    @Id
    private Long id;
}
