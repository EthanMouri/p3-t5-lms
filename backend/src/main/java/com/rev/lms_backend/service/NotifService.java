package com.rev.lms_backend.service;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.rev.lms_backend.dto.CreateNotifRequest;
import com.rev.lms_backend.dto.NotificationResponse;
import com.rev.lms_backend.dto.SentNotifResponse;
import com.rev.lms_backend.enums.Audience;
import com.rev.lms_backend.enums.NotificationType;
import com.rev.lms_backend.enums.Roles;
import com.rev.lms_backend.model.NotifRecipient;
import com.rev.lms_backend.model.Notification;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.NotifRecipientRepository;
import com.rev.lms_backend.repository.NotifRepository;

@Service
public class NotifService implements NotifPublisher {
    private static final Set<NotificationType> SYSTEM_TYPES = 
            Set.of(NotificationType.ASSESSMENT_SCORE, NotificationType.ENROLLMENT);

    private final NotifRepository notifRepository;
    private final NotifRecipientRepository notifRecipientRepository;
    private final RecipientDirectory recipientDirectory;

    public NotifService(NotifRepository notifRepository, NotifRecipientRepository notifRecipientRepository, 
                        RecipientDirectory recipientDirectory) {
        this.notifRepository = notifRepository;
        this.notifRecipientRepository = notifRecipientRepository;
        this.recipientDirectory = recipientDirectory;
    }

    @Override
    @Transactional 
    public void notifyGradePosted(Integer studentId, String assessmentName, int pointGrade, int pointTotal) {
        long percent = pointTotal > 0 ? Math.round(pointGrade * 100.0 / pointTotal) : 0;
        sendSystemNotification(studentId, NotificationType.ASSESSMENT_SCORE, 
                "Grade Posted: " + assessmentName,
                "You scored %d / %d (%d%%) on %s".formatted(pointGrade, pointTotal, percent, assessmentName));
    }

    @Override 
    @Transactional 
    public void notifyEnrolled(Integer studentId, String className) {
        sendSystemNotification(studentId, NotificationType.ENROLLMENT, 
                "Enrolled in Class: " + className,
                "You have been enrolled in %s".formatted(className));
    }

    private void sendSystemNotification(Integer studentId, NotificationType type, String title, String body) {
        var notif = new Notification(title, body, type, Audience.USER, null);
        notif.setTargetUserId(studentId);
        notifRepository.save(notif);
        notifRecipientRepository.save(new NotifRecipient(notif, studentId));
    }

    @Transactional 
    public SentNotifResponse create(CreateNotifRequest request, Users user){
        if(!user.getRoles().equals(Roles.ADMIN) && !user.getRoles().equals(Roles.TEACHER)){
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only teachers and admins can send notifications");
        }

        if(SYSTEM_TYPES.contains(request.type())){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, request.type() + " notifications are sent automatically");
        }

        var notif = new Notification(request.title().trim(), request.message().trim(), request.type(), 
                        request.audienceType(), user.getUserId());
        Set<Integer> userIds = new LinkedHashSet<>(resolveRecipients(request, user, notif));
        if(userIds.isEmpty()){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This audience has no recipients");
        }

        notifRepository.save(notif);
        notifRecipientRepository.saveAll(userIds.stream().map(id -> new NotifRecipient(notif, id)).toList());
        return SentNotifResponse.from(notif, userIds.size(), 0);
    }

    private List<Integer> resolveRecipients(CreateNotifRequest request, Users user, Notification notif){
        return switch(request.audienceType()){
            case USER -> {
                Integer target = require(request.targetUserId(), "targetUserId");
                if(!recipientDirectory.userExists(target)){
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User " + target + " not found");
                }

                if(user.getRoles().equals(Roles.TEACHER) && !recipientDirectory.isStudentOfTeacher(user.getUserId(), target)){
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only notify students in your classes");
                }

                notif.setTargetUserId(target);
                yield List.of(target);
            }
            case CLASS -> {
                Integer classId = require(request.targetClassId(), "targetClassId");
                if (!recipientDirectory.classExists(classId)) {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Class " + classId + " not found");
                }
                if (user.getRoles().equals(Roles.TEACHER) && !recipientDirectory.isTeacherOfClass(user.getUserId(), classId)) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only notify classes you teach");
                }
                notif.setTargetClassId(classId);
                yield recipientDirectory.studentsInClass(classId);
            }
            case ROLE -> {
                requireAdmin(user);
                Roles role = parseRole(require(request.targetRole(), "targetRole"));
                notif.setTargetRole(role.name());
                yield recipientDirectory.usersWithRole(role);
            }
            case ALL -> {
                requireAdmin(user);
                yield recipientDirectory.allUsers();
            }
        };
    }

    private static Roles parseRole(String value){
        try{
            return Roles.valueOf(value.toUpperCase());
        } catch (IllegalArgumentException e){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown role: " + value);
        }
    }

    private static <T> T require(T value, String field){
        if(value == null){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " is required for this audience");
        }
        return value;
    }

    private static void requireAdmin(Users user){
        if(!user.getRoles().equals(Roles.ADMIN)){
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only admins can notify a whole role or everyone");
        }
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> inbox(Users user){
        return notifRecipientRepository.findInbox(user.getUserId()).stream().map(NotificationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount(Users user) {
        return notifRecipientRepository.countByUserIdAndReadAtIsNull(user.getUserId());
    }

    @Transactional
    public void markRead(Integer notificationId, Users user) {
        // Looking up by (notification, user) means you can only mark your own copy as read
        var r = notifRecipientRepository.findByNotificationIdAndUserId(notificationId, user.getUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
        r.markRead(); // saved automatically when the transaction commits
    }

    @Transactional
    public int markAllRead(Users user) {
        return notifRecipientRepository.markAllRead(user.getUserId(), Instant.now());
    }

    @Transactional(readOnly = true)
    public List<SentNotifResponse> sent(Users user){
        if(!user.getRoles().equals(Roles.ADMIN) && !user.getRoles().equals(Roles.TEACHER)){
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have permission to view sent notifications");
        }
        return notifRepository.findByCreatedByOrderByCreatedAtDesc(user.getUserId()).stream()
                .map(n -> SentNotifResponse.from(n, notifRecipientRepository.countByNotificationId(n.getId()), 
                        notifRecipientRepository.countByNotificationIdAndReadAtIsNull(n.getId())))
                .toList();
    }

    @Transactional
    public void delete(Integer notificationId, Users user){
        var notif = notifRepository.findById(notificationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
        if(!user.getUserId().equals(notif.getCreatedBy()) && !user.getRoles().equals(Roles.ADMIN)){
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have permission to delete this notification");
        }
        notifRecipientRepository.deleteByNotificationId(notificationId);
        notifRepository.delete(notif);
    }

}
