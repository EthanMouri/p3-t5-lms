package com.rev.lms.notificationreporting.repository;

import com.rev.lms.notificationreporting.domain.NotificationRecipient;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRecipientRepository extends JpaRepository<NotificationRecipient, Integer> {
    @Query("SELECT r FROM NotificationRecipient r JOIN FETCH r.notification n WHERE r.userId = :userId ORDER BY n.createdAt DESC")
    List<NotificationRecipient> findInbox(@Param("userId") Integer userId);

    long countByUserIdAndReadAtIsNull(Integer userId);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<NotificationRecipient> findByNotificationIdAndUserId(Integer notificationId, Integer userId);
    long countByNotificationId(Integer notificationId);
    long countByNotificationIdAndReadAtIsNotNull(Integer notificationId);
    List<NotificationRecipient> findByUserIdAndReadAtIsNull(Integer userId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE NotificationRecipient r SET r.readAt = :now WHERE r.userId = :userId AND r.readAt IS NULL")
    int markAllRead(@Param("userId") Integer userId, @Param("now") Instant now);

    void deleteByNotificationId(Integer notificationId);
}
