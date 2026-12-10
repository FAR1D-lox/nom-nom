package com.nomnom.comment_service.service.impl;

import com.nomnom.ExpiredDeletionCleanup;
import com.nomnom.SoftDeleteSettings;
import com.nomnom.comment_service.repository.CommentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ExpiredDeletionCleanupImpl implements ExpiredDeletionCleanup {

    private final CommentRepository repository;

    @Transactional
    @Scheduled(fixedDelayString = SoftDeleteSettings.CLEANUP_INTERVAL_PROPERTY)
    @Override
    public void purgeExpired() {
        repository.purgeExpired();
    }
}
