package com.nomnom.notification_service.repository;

import com.nomnom.notification_service.entity.NotificationEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface NotificationRepository extends JpaRepository<NotificationEntity, Long> {

    List<NotificationEntity> findByUserIdAndNotifiedAtAfterOrderByIdDesc(Long userId, Instant cutoff, Pageable page);

    List<NotificationEntity> findByUserIdAndNotifiedAtAfterAndIdLessThanOrderByIdDesc(
            Long userId, Instant cutoff, Long cursor, Pageable page);

    @Modifying
    @Query("delete from NotificationEntity n where n.notifiedAt <= :cutoff")
    void purgeExpired(@Param("cutoff") Instant cutoff);

    @Modifying
    @NativeQuery("INSERT INTO notification_receipts (id) VALUES (:id) ON CONFLICT DO NOTHING")
    int recordReceipt(@Param("id") String id);
}
