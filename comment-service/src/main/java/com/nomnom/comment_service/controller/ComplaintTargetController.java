package com.nomnom.comment_service.controller;

import com.nomnom.comment_service.repository.CommentRepository;
import com.nomnom.comment_service.repository.ExistingRecipeRepository;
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

    private final CommentRepository commentRepository;
    private final ExistingRecipeRepository recipeRepository;

    @RequestMapping(value = "/comments/{commentId}", method = RequestMethod.HEAD)
    public ResponseEntity<Void> checkComplaintTarget(@PathVariable("commentId") Long commentId) {
        var recipe = commentRepository.findById(commentId)
                .flatMap(comment -> recipeRepository.findById(comment.getRecipeId()))
                .filter(targetRecipe -> !targetRecipe.isBanned());
        return recipe.isEmpty() ? ResponseEntity.notFound().build()
                : ResponseEntity.noContent().header("X-Recipe-Id", recipe.get().getId().toString()).build();
    }
}
