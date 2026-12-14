package com.nomnom.user_service;

import com.nomnom.UserRegisteredEvent;
import com.nomnom.UserRole;
import com.nomnom.user_service.entity.OutboxEvent;
import com.nomnom.user_service.service.UserService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
class UserServiceApplicationTests {

    @Autowired
    private UserService users;

    @Autowired
    private EntityManager entityManager;

	@Test
	void contextLoads() {
	}

    @Test
    @Transactional
    void emitsTheTenthFollowerOnlyOnceEvenAfterUnfollowingAndRestoration() {
        Long targetId = 110L;
        users.createUserProfile(new UserRegisteredEvent(targetId, "milestone_target", UserRole.DEFAULT));
        for (long followerId = 120; followerId < 130; followerId++) {
            users.createUserProfile(new UserRegisteredEvent(followerId, "milestone_" + followerId, UserRole.DEFAULT));
            users.addSubscription(followerId, targetId);
        }

        users.removeSubscription(129L, targetId);
        users.addSubscription(129L, targetId);
        users.removeProfile(129L);
        Long deletionId = entityManager.createQuery("""
                        select e.id from OutboxEvent e where e.aggregateId = :userId and e.eventType = :eventType
                        """, Long.class)
                .setParameter("userId", 129L)
                .setParameter("eventType", OutboxEvent.USER_REMOVED)
                .getSingleResult();
        users.restoreProfile(129L, deletionId);

        assertEquals(10L, entityManager.createQuery(
                        "select u.subscribersCount from UserEntity u where u.id = :id", Long.class)
                .setParameter("id", targetId)
                .getSingleResult());
        assertEquals(1L, entityManager.createQuery("""
                        select count(e) from OutboxEvent e where e.eventType = :eventType and e.milestoneKey = :key
                        """, Long.class)
                .setParameter("eventType", OutboxEvent.USER_SUBSCRIBED)
                .setParameter("key", "110:10")
                .getSingleResult());
    }

}
