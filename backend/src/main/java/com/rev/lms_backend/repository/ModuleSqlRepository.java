/** Reads module names, order, and content references from MySQL. */
package com.rev.lms_backend.repository;

import com.rev.lms_backend.dto.response.ModuleItemSummary;
import com.rev.lms_backend.dto.response.ModuleSummary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

/** SQL controls course membership and display position, including after a move. */
@Repository
public class ModuleSqlRepository {
    private final JdbcTemplate jdbc;

    /** Reuses Spring's configured MySQL connection. */
    public ModuleSqlRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Loads module headers in saved order; item lists are filled by the service. */
    public List<ModuleSummary> findModules(int courseId) {
        return jdbc.query("""
            SELECT module_id, name, position FROM course_modules
            WHERE class_id = ? ORDER BY position, module_id
            """, (row, index) -> new ModuleSummary(row.getString("module_id"),
                row.getString("name"), row.getInt("position"), List.of()), courseId);
    }

    /** Reads ordered references and assessment titles, constrained to the same course. */
    public List<ModuleItemSummary> findItems(int courseId) {
        return jdbc.query("""
            SELECT i.item_id, i.module_id, i.kind, i.lesson_id, i.assessment_id,
                   i.position, a.name AS assessment_title
            FROM module_items i
            JOIN course_modules m ON m.module_id = i.module_id AND m.class_id = i.class_id
            LEFT JOIN assessments a ON a.assessment_id = i.assessment_id AND a.class_id = i.class_id
            WHERE i.class_id = ? AND (i.kind = 'LESSON' OR a.deleted_at IS NULL) ORDER BY m.position, m.module_id, i.position, i.item_id
            """, (row, index) -> new ModuleItemSummary(row.getString("item_id"),
                row.getString("module_id"), "LESSON".equals(row.getString("kind")) ? "lesson" : "assessment",
                row.getString("lesson_id"), row.getObject("assessment_id", Integer.class),
                row.getInt("position"), row.getString("assessment_title")), courseId);
    }

    /** Resolves a lesson only through its course's registered SQL membership. */
    public Optional<String> findLessonModule(int courseId, String lessonId) {
        return jdbc.query("""
            SELECT i.module_id FROM module_items i
            JOIN course_modules m ON m.module_id = i.module_id AND m.class_id = i.class_id
            WHERE i.class_id = ? AND i.lesson_id = ? AND i.kind = 'LESSON'
            """, (row, index) -> row.getString("module_id"), courseId, lessonId).stream().findFirst();
    }
    /** Locks the containing module so concurrent lesson inserts receive distinct positions. */
    public void lockModule(int courseId, String moduleId) {
        var found = jdbc.query("SELECT module_id FROM course_modules WHERE class_id = ? AND module_id = ? FOR UPDATE",
            (row, index) -> row.getString("module_id"), courseId, moduleId);
        if (found.isEmpty()) throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.NOT_FOUND, "Module not found in this course.");
    }

    /** Appends a newly created lesson reference inside the caller's SQL transaction. */
    public void insertLesson(int courseId, String moduleId, String lessonId) {
        Integer position = jdbc.queryForObject("SELECT COALESCE(MAX(position), -1) + 1 FROM module_items WHERE class_id = ? AND module_id = ?",
            Integer.class, courseId, moduleId);
        jdbc.update("INSERT INTO module_items (item_id, class_id, module_id, kind, lesson_id, assessment_id, position) VALUES (?, ?, ?, 'LESSON', ?, NULL, ?)",
            java.util.UUID.randomUUID().toString(), courseId, moduleId, lessonId, position == null ? 0 : position);
        jdbc.update("UPDATE classes SET lesson_count = (SELECT COUNT(*) FROM module_items WHERE class_id = ? AND kind = 'LESSON') WHERE class_id = ?", courseId, courseId);
    }

    /** Serializes organization changes within one course, without blocking other courses. */
    public void lockCourse(int courseId) {
        var rows = jdbc.query("SELECT class_id FROM classes WHERE class_id = ? FOR UPDATE",
            (row, index) -> row.getInt("class_id"), courseId);
        if (rows.isEmpty()) throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.NOT_FOUND, "Course not found.");
    }

    /** Reads the context needed by the new-lesson editor without loading all course items. */
    public Optional<ModuleSummary> findModule(int courseId, String moduleId) {
        return jdbc.query("SELECT module_id, name, position FROM course_modules WHERE class_id = ? AND module_id = ?",
            (row, index) -> new ModuleSummary(row.getString("module_id"), row.getString("name"),
                row.getInt("position"), List.of()), courseId, moduleId).stream().findFirst();
    }

    /** Resolves membership and the module name together for an existing lesson editor. */
    public Optional<ModuleSummary> findLessonModuleSummary(int courseId, String lessonId) {
        return jdbc.query("""
            SELECT m.module_id, m.name, m.position FROM course_modules m
            JOIN module_items i ON i.module_id = m.module_id AND i.class_id = m.class_id
            WHERE i.class_id = ? AND i.lesson_id = ? AND i.kind = 'LESSON'
            """, (row, index) -> new ModuleSummary(row.getString("module_id"), row.getString("name"),
                row.getInt("position"), List.of()), courseId, lessonId).stream().findFirst();
    }

    /** Adds a named grouping object with its own UUID, independent of repeated names. */
    public void insertModule(int courseId, String moduleId, String name, int authorId) {
        Integer position = jdbc.queryForObject("SELECT COALESCE(MAX(position), -1) + 1 FROM course_modules WHERE class_id = ?", Integer.class, courseId);
        jdbc.update("INSERT INTO course_modules (module_id, class_id, name, position, created_by) VALUES (?, ?, ?, ?, ?)",
            moduleId, courseId, name, position == null ? 0 : position, authorId);
    }

    /** Renames display text without changing any content references. */
    public void renameModule(int courseId, String moduleId, String name) {
        jdbc.update("UPDATE course_modules SET name = ? WHERE class_id = ? AND module_id = ?", name, courseId, moduleId);
    }

    /** Counts both registered content and assessment metadata owned by the other feature. */
    public boolean hasModuleContent(int courseId, String moduleId) {
        Integer count = jdbc.queryForObject("""
            SELECT (SELECT COUNT(*) FROM module_items WHERE class_id = ? AND module_id = ?)
                 + (SELECT COUNT(*) FROM assessments WHERE class_id = ? AND module_id = ? AND deleted_at IS NULL)
            """, Integer.class, courseId, moduleId, courseId, moduleId);
        return count != null && count > 0;
    }

    /** Removes an already-checked empty module; never cascades into lessons or assessments. */
    public void deleteEmptyModule(int courseId, String moduleId) {
        jdbc.update("DELETE FROM course_modules WHERE class_id = ? AND module_id = ?", courseId, moduleId);
    }

    /** Applies a validated complete module order inside the current SQL transaction. */
    public void setModuleOrder(int courseId, List<String> ids) {
        for (int index = 0; index < ids.size(); index++)
            jdbc.update("UPDATE course_modules SET position = ? WHERE class_id = ? AND module_id = ?", index, courseId, ids.get(index));
    }

    /** Applies a validated mixed lesson/assessment order within one module. */
    public void setItemOrder(int courseId, String moduleId, List<String> ids) {
        for (int index = 0; index < ids.size(); index++)
            jdbc.update("UPDATE module_items SET position = ? WHERE class_id = ? AND module_id = ? AND item_id = ?", index, courseId, moduleId, ids.get(index));
    }

    /** Changes only the containing module, keeping the same lesson and row identities. */
    public void moveLesson(int courseId, String lessonId, String targetId) {
        jdbc.update("UPDATE module_items SET module_id = ? WHERE class_id = ? AND lesson_id = ? AND kind = 'LESSON'", targetId, courseId, lessonId);
    }

    /** Removes the course reference; the Mongo document is archived separately for recovery. */
    public void deleteLessonReference(int courseId, String lessonId) {
        jdbc.update("DELETE FROM module_items WHERE class_id = ? AND lesson_id = ? AND kind = 'LESSON'", courseId, lessonId);
        jdbc.update("UPDATE classes SET lesson_count = (SELECT COUNT(*) FROM module_items WHERE class_id = ? AND kind = 'LESSON') WHERE class_id = ?", courseId, courseId);
    }

}
