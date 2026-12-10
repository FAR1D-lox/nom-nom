package com.nomnom.ingredient_service.service.impl;

import com.nomnom.ExpiredDeletionCleanup;
import com.nomnom.SoftDeleteSettings;
import com.nomnom.ingredient_service.repository.IngredientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ExpiredDeletionCleanupImpl implements ExpiredDeletionCleanup {

    private final IngredientRepository repository;

    @Transactional
    @Scheduled(fixedDelayString = SoftDeleteSettings.CLEANUP_INTERVAL_PROPERTY)
    @Override
    public void purgeExpired() {
        repository.purgeExpired();
    }
}
