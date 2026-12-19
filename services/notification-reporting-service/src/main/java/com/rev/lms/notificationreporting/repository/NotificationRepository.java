package com.rev.lms.notificationreporting.repository;

import com.rev.lms.notificationreporting.domain.Notification;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, Integer> {
    List<Notification> findByCreatedByOrderByCreatedAtDesc(Integer createdBy);
    boolean existsBySourceEventId(String sourceEventId);
}
