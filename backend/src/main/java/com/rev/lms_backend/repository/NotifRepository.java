package com.rev.lms_backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.rev.lms_backend.model.Notification;

public interface NotifRepository extends JpaRepository<Notification, Integer> {
    /** Notifications a teacher/admin has sent, newest first. */
    List<Notification> findByCreatedByOrderByCreatedAtDesc(Integer createdBy);
}
