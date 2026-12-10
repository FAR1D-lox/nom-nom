package com.nomnom.comment_service.service.impl;

import com.nomnom.comment_service.repository.CommentRepository;
import com.nomnom.comment_service.repository.ExistingRecipeRepository;
import com.nomnom.comment_service.service.CommentService;
import com.nomnom.comment_service.service.ExistingRecipeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ExistingRecipeServiceImpl implements ExistingRecipeService {

    private final ExistingRecipeRepository existingRecipeRepository;
    private final CommentService commentService;
    private final CommentRepository commentRepository;

    @Transactional
    @Override
    public void addRecipe(Long recipeId) {
        existingRecipeRepository.insertIfNotExists(recipeId);

    }

    @Transactional
    @Override
    public void removeRecipeAndAllComments(Long recipeId) {
        commentRepository.lockRecipe(recipeId);
        existingRecipeRepository.markRemoved(recipeId);
        commentService.removeCommentsByRecipe(recipeId);
    }

    @Transactional
    @Override
    public void banRecipe(Long recipeId) {
        existingRecipeRepository.setBanned(recipeId, true);
    }

    @Transactional
    @Override
    public void unbanRecipe(Long recipeId) {
        existingRecipeRepository.setBanned(recipeId, false);
    }

    @Override
    @Transactional
    public void restoreRecipe(Long recipeId) {
        commentRepository.lockRecipe(recipeId);
        existingRecipeRepository.restore(recipeId);
        commentService.restoreCommentsByRecipe(recipeId);
    }
}
