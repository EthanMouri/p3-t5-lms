package com.rev.lms_backend.repository;

import com.rev.lms_backend.model.ClassModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ClassRepository extends JpaRepository<ClassModel, Integer> {

    List<ClassModel> findByTeacherId(Integer teacherId);

    @Query(value = """
        SELECT c.*
        FROM classes c
        JOIN student_classes sc ON sc.class_id = c.class_id
        WHERE sc.student_id = :studentId
        ORDER BY c.class_id
        """, nativeQuery = true)
    List<ClassModel> findEnrolledClassesByStudentId(@Param("studentId") Integer studentId);
}
