package com.nomnom.authorization_service.repository;

import com.nomnom.authorization_service.entity.RecoveryChallenge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RecoveryChallengeRepository extends JpaRepository<RecoveryChallenge, Long> {

    @Modifying
    @Query("DELETE FROM RecoveryChallenge c WHERE c.requestWindowEndsAt <= CURRENT_TIMESTAMP")
    void purgeExpired();
}
