package com.rev.lms_backend.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.rev.lms_backend.model.NotifRecipient;

public interface NotifRecipientRepository extends JpaRepository<NotifRecipient, Integer> {
    @Query("""
        SELECT r FROM NotifRecipient r
        JOIN FETCH r.notification n
        WHERE r.userId = :userId
        ORDER BY n.createdAt DESC
    """)
    List<NotifRecipient> findInbox(@Param("userId") Integer userId);

    long countByUserIdAndReadAtIsNull(Integer userId);

    Optional<NotifRecipient> findByNotificationIdAndUserId(Integer notificationId, Integer userId);

    long countByNotificationId(Integer notificationId);

    long countByNotificationIdAndReadAtIsNull(Integer notificationId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE NotifRecipient r SET r.readAt = :now WHERE r.userId = :userId AND r.readAt IS NULL")
    int markAllRead(@Param("userId") Integer userId, @Param("now") Instant now);

    @Modifying
    @Query("DELETE FROM NotifRecipient r WHERE r.notification.id = :notificationId")
    void deleteByNotificationId(@Param("notificationId") Integer notificationId);
}
