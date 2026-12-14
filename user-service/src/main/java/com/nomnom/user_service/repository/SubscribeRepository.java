package com.nomnom.user_service.repository;

import com.nomnom.NotificationCounterChange;

import com.nomnom.user_service.entity.SubscribeEntity;
import com.nomnom.user_service.entity.UserEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface SubscribeRepository extends JpaRepository<SubscribeEntity, Long> {

    @Query(value = """
        SELECT u.*\s
        FROM users u\s
        INNER JOIN (SELECT subscriber_id FROM subscribes WHERE subscription_id = :user_id AND will_removed_at IS NULL) s\s
        ON u.id = s.subscriber_id\s
        WHERE u.will_removed_at IS NULL
        """, nativeQuery = true)
    List<UserEntity> findSubscribersById(@Param("user_id") Long userId, Pageable pageable);

    @Query(value = """
        SELECT u.*\s
        FROM users AS u\s
        INNER JOIN (SELECT subscription_id FROM subscribes WHERE subscriber_id = :user_id AND will_removed_at IS NULL) AS s\s
        ON s.subscription_id = u.id
        WHERE u.will_removed_at IS NULL
        """, nativeQuery = true)
    List<UserEntity> findSubscriptionsById(@Param("user_id") Long userId, Pageable pageable);

    boolean existsBySubscriberIdAndSubscriptionId(Long myId, Long otherId);

    @Modifying(clearAutomatically = true)
    @NativeQuery("""
            DELETE FROM subscribes
            WHERE subscriber_id = :my_id AND subscription_id = :other_id AND will_removed_at IS NULL
            """)
    void deleteBySubscriberIdAndSubscriptionId(
            @Param("my_id") Long myId,
            @Param("other_id") Long otherId
    );

    @Modifying
    @NativeQuery("""
            DELETE FROM subscribes WHERE will_removed_at <= CURRENT_TIMESTAMP
            """)
    void purgeExpired();

    @Modifying
    @NativeQuery("""
            WITH removed AS (
                UPDATE subscribes SET will_removed_at = :deadline
                WHERE (subscriber_id = :id OR subscription_id = :id) AND will_removed_at IS NULL
                RETURNING subscriber_id, subscription_id
            ), affected AS (
                SELECT subscription_id AS id, true AS follower_lost
                FROM removed WHERE subscriber_id = :id
                UNION ALL
                SELECT subscriber_id, false
                FROM removed WHERE subscription_id = :id
            )
            UPDATE users u
            SET subscribers_count = GREATEST(u.subscribers_count - counts.followers, 0),
                subscriptions_count = GREATEST(u.subscriptions_count - counts.following, 0)
            FROM (
                SELECT id, COUNT(*) FILTER (WHERE follower_lost) AS followers,
                           COUNT(*) FILTER (WHERE NOT follower_lost) AS following
                FROM affected GROUP BY id
            ) counts
            WHERE u.id = counts.id AND u.will_removed_at IS NULL
            """)
    void markRemovedByUser(@Param("id") Long userId, @Param("deadline") Instant deadline);

    @NativeQuery("""
            WITH restored AS (
                UPDATE subscribes s SET will_removed_at = NULL
                WHERE (s.subscriber_id = :id OR s.subscription_id = :id)
                  AND s.will_removed_at > CURRENT_TIMESTAMP
                  AND EXISTS (SELECT 1 FROM users u WHERE u.id = s.subscriber_id AND u.will_removed_at IS NULL)
                  AND EXISTS (SELECT 1 FROM users u WHERE u.id = s.subscription_id AND u.will_removed_at IS NULL)
                RETURNING subscriber_id, subscription_id
            ), changes AS (
                SELECT subscription_id AS id, true AS subscriber FROM restored
                UNION ALL
                SELECT subscriber_id, false FROM restored
            ), totals AS (
                SELECT id, COUNT(*) FILTER (WHERE subscriber) AS subscribers,
                    COUNT(*) FILTER (WHERE NOT subscriber) AS subscriptions
                FROM changes GROUP BY id
            ), updated AS (
                UPDATE users u
                SET subscribers_count = u.subscribers_count + totals.subscribers,
                    subscriptions_count = u.subscriptions_count + totals.subscriptions
                FROM totals WHERE totals.id = u.id
                RETURNING u.id, u.subscribers_count, totals.subscribers
            )
            SELECT id AS "userId", subscribers_count - subscribers AS "previousCount",
                   subscribers_count AS "currentCount" FROM updated WHERE subscribers > 0
            """)
    List<NotificationCounterChange> restoreEligibleSubscriptions(@Param("id") Long userId);

    @NativeQuery("""
            SELECT subscription_id FROM subscribes WHERE subscriber_id = :id
            UNION
            SELECT subscriber_id FROM subscribes WHERE subscription_id = :id
            """)
    List<Long> findLinkedUserIds(@Param("id") Long userId);
}
