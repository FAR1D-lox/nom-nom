package com.nomnom.authorization_service.service.impl;

import com.nomnom.authorization_service.repository.RecoveryChallengeRepository;
import com.nomnom.ExpiredDeletionCleanup;
import com.nomnom.SoftDeleteSettings;
import com.nomnom.authorization_service.repository.AuthorizationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ExpiredDeletionCleanupImpl implements ExpiredDeletionCleanup {

    private final AuthorizationRepository repository;

    private final RecoveryChallengeRepository recoveryChallenges;

    @Transactional
    @Scheduled(fixedDelayString = SoftDeleteSettings.CLEANUP_INTERVAL_PROPERTY)
    @Override
    public void purgeExpired() {
        recoveryChallenges.purgeExpired();
        repository.purgeExpired();
    }
}
