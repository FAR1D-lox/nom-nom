package com.nomnom.user_service.repository;

import com.nomnom.user_service.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface UserRepository extends JpaRepository<UserEntity, Long> {
    @NativeQuery("SELECT EXISTS (SELECT 1 FROM users WHERE username = :username)")
    boolean existsByUsername(@Param("username") String username);

    @Modifying
    @NativeQuery("UPDATE users SET will_removed_at = :deadline WHERE id = :id AND will_removed_at IS NULL")
    int markRemoved(@Param("id") Long userId, @Param("deadline") Instant deadline);

    @Modifying(clearAutomatically = true)
    @NativeQuery("""
            UPDATE users SET subscribers_count = subscribers_count + 1 WHERE id = :user_id
            """)
    void incrementSubscribersCount(@Param("user_id") Long userId);

    @NativeQuery("SELECT subscribers_count FROM users WHERE id = :id")
    Optional<Long> readSubscribersCount(@Param("id") Long userId);

    @NativeQuery("SELECT username FROM users WHERE id = :id AND will_removed_at IS NULL AND NOT banned")
    Optional<String> findSearchableUsername(@Param("id") Long userId);

    @Modifying(clearAutomatically = true)
    @NativeQuery("""
            UPDATE users SET subscribers_count = GREATEST(subscribers_count - 1, 0) WHERE id = :user_id
            """)
    void decrementSubscribersCount(@Param("user_id") Long userId);

    @Modifying(clearAutomatically = true)
    @NativeQuery("""
            UPDATE users SET subscriptions_count = subscriptions_count + 1 WHERE id = :user_id
            """)
    void incrementSubscriptionsCount(@Param("user_id") Long userId);

    @Modifying(clearAutomatically = true)
    @NativeQuery("""
            UPDATE users SET subscriptions_count = GREATEST(subscriptions_count - 1, 0) WHERE id = :user_id
            """)
    void decrementSubscriptionsCount(@Param("user_id") Long userId);

    @Modifying
    @NativeQuery("""
            DELETE FROM users WHERE will_removed_at <= CURRENT_TIMESTAMP
            """)
    void purgeExpired();

    @NativeQuery("""
            SELECT 1 FROM pg_advisory_xact_lock(hashtextextended('user:' || CAST(:userId AS text), 0))
            """)
    Integer lockUser(@Param("userId") Long userId);

    @Modifying
    @NativeQuery("UPDATE users SET will_removed_at = NULL, subscribers_count = 0, subscriptions_count = 0 WHERE id = :id AND deletion_id = :deletionId AND will_removed_at > CURRENT_TIMESTAMP")
    int restoreUser(@Param("id") Long userId, @Param("deletionId") Long deletionId);

    @Modifying
    @NativeQuery("""
            UPDATE users SET banned = :banned, moderation_event_id = :eventId
            WHERE id = :id AND (moderation_event_id IS NULL OR moderation_event_id < :eventId)
            """)
    int applyModeration(@Param("id") Long userId, @Param("banned") boolean banned, @Param("eventId") Long eventId);

    @Modifying
    @NativeQuery("UPDATE users SET deletion_id = :deletionId WHERE id = :id")
    void recordDeletionId(@Param("id") Long userId, @Param("deletionId") Long deletionId);
}
