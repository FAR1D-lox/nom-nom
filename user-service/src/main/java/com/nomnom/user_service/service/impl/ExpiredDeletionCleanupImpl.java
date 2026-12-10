package com.nomnom.user_service.service.impl;

import com.nomnom.ExpiredDeletionCleanup;
import com.nomnom.SoftDeleteSettings;
import com.nomnom.user_service.repository.SubscribeRepository;
import com.nomnom.user_service.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ExpiredDeletionCleanupImpl implements ExpiredDeletionCleanup {

    private final UserRepository repository;
    private final SubscribeRepository subscribeRepository;

    @Transactional
    @Scheduled(fixedDelayString = SoftDeleteSettings.CLEANUP_INTERVAL_PROPERTY)
    @Override
    public void purgeExpired() {
        subscribeRepository.purgeExpired();
        repository.purgeExpired();
    }
}
