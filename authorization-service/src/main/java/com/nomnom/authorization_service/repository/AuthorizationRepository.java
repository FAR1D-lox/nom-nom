package com.nomnom.authorization_service.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import com.nomnom.authorization_service.entity.AuthorizationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

@Repository
public interface AuthorizationRepository extends JpaRepository<AuthorizationEntity, Long> {
    @Modifying
    @NativeQuery("INSERT INTO account_setup (id) VALUES (1) ON CONFLICT DO NOTHING")
    int claimAccountSetup();

    @NativeQuery("SELECT EXISTS (SELECT 1 FROM auth)")
    boolean hasAccounts();

    @NativeQuery("""
            SELECT EXISTS (SELECT 1 FROM auth WHERE id <> :id AND (username = :username OR mail = :mail))
            """)
    boolean existsForOtherAccount(@Param("id") Long id, @Param("username") String username,
                                  @Param("mail") String mail);

    Optional<AuthorizationEntity> findByUsername(String username);

    @NativeQuery("SELECT EXISTS (SELECT 1 FROM auth WHERE username = :username OR mail = :mail)")
    boolean existsIncludingRemoved(@Param("username") String username, @Param("mail") String mail);

    @Modifying
    @NativeQuery("""
            DELETE FROM auth WHERE will_removed_at <= CURRENT_TIMESTAMP
            """)
    void purgeExpired();

    @Modifying
    @NativeQuery("""
            UPDATE auth SET will_removed_at = :deadline, deletion_id = :deletionId
            WHERE id = :id AND will_removed_at IS NULL
            """)
    void markRemoved(@Param("id") Long id, @Param("deadline") Instant deadline, @Param("deletionId") Long deletionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM AuthorizationEntity a WHERE a.id = :id")
    Optional<AuthorizationEntity> findActiveForUpdate(@Param("id") Long id);

    @NativeQuery("SELECT * FROM auth WHERE mail = :mail FOR UPDATE")
    Optional<AuthorizationEntity> findForRecovery(@Param("mail") String mail);

    @Modifying
    @NativeQuery("UPDATE auth SET will_removed_at = NULL WHERE id = :id AND will_removed_at > CURRENT_TIMESTAMP")
    int restoreAccount(@Param("id") Long userId);
}
