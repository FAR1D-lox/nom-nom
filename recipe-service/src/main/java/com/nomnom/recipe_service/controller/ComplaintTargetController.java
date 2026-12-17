package com.nomnom.recipe_service.controller;

import com.nomnom.recipe_service.enums.RecipeStatus;
import com.nomnom.recipe_service.repository.RecipeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/internal/complaint-targets")
public class ComplaintTargetController {

    private final RecipeRepository repository;

    @RequestMapping(value = "/recipes/{recipeId}", method = RequestMethod.HEAD)
    public ResponseEntity<Void> checkComplaintTarget(@PathVariable("recipeId") Long recipeId) {
        boolean available = repository.existsByIdAndStatus(recipeId, RecipeStatus.ALLOWED);
        return available ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }
}
