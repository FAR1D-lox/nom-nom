package com.nomnom.comment_service.service.impl;

import com.nomnom.comment_service.repository.ExistingRecipeRepository;
import com.nomnom.comment_service.service.ExistingRecipeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ExistingRecipeServiceImpl implements ExistingRecipeService {

    private final ExistingRecipeRepository repository;

    @Transactional
    @Override
    public void addRecipe(Long recipeId) {
        repository.insertIfNotExists(recipeId);
    }

    @Transactional
    @Override
    public void removeRecipe(Long recipeId) {
        repository.deleteById(recipeId);
    }
}
