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
    Optional<NotificationRecipient> findByNotificationIdAndUserId(Integer notificationId, Integer userId);
    long countByNotificationId(Integer notificationId);
    long countByNotificationIdAndReadAtIsNull(Integer notificationId);

    @Query("SELECT DISTINCT r.userId FROM NotificationRecipient r JOIN r.notification n " +
           "WHERE n.targetClassId = :classId")
    List<Integer> findDistinctUserIdsByTargetClassId(@Param("classId") Integer classId);

    @Query("SELECT DISTINCT r.userId FROM NotificationRecipient r JOIN r.notification n " +
           "WHERE n.targetRole = :role")
    List<Integer> findDistinctUserIdsByTargetRole(@Param("role") String role);

    @Query("SELECT DISTINCT r.userId FROM NotificationRecipient r")
    List<Integer> findDistinctUserIds();

    @Modifying(clearAutomatically = true)
    @Query("UPDATE NotificationRecipient r SET r.readAt = :now WHERE r.userId = :userId AND r.readAt IS NULL")
    int markAllRead(@Param("userId") Integer userId, @Param("now") Instant now);

    void deleteByNotificationId(Integer notificationId);
}
