package com.rev.lms_backend.service;

/**
 * What OTHER modules call to send automatic notifications. Inject this interface
 * (not NotificationService) so modules depend on a small contract, per the HLD.
 *
 * Call these inside your own @Transactional method: if your work rolls back,
 * the notification rolls back with it, so students are never told about a grade
 * or enrollment that didn't save.
 */
public interface NotifPublisher {

    /** Module 4, when a row is written to the grades table. */
    void notifyGradePosted(Integer studentId, String assessmentName, int pointGrade, int pointTotal);

    /** Module 4, after a student is added to student_classes. */
    void notifyEnrolled(Integer studentId, String className);
}