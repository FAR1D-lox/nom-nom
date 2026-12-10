package com.nomnom.recipe_service.service.impl;

import com.nomnom.ExpiredDeletionCleanup;
import com.nomnom.SoftDeleteSettings;
import com.nomnom.recipe_service.repository.RecipeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ExpiredDeletionCleanupImpl implements ExpiredDeletionCleanup {

    private final RecipeRepository recipeRepository;

    @Override
    @Transactional
    @Scheduled(fixedDelayString = SoftDeleteSettings.CLEANUP_INTERVAL_PROPERTY)
    public void purgeExpired() {
        recipeRepository.purgeExpired();
    }
}
