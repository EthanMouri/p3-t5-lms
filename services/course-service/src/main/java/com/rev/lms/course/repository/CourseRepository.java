package com.rev.lms.course.repository;

import com.rev.lms.course.dto.CoursePage;
import com.rev.lms.course.dto.CourseRequest;
import com.rev.lms.course.model.Course;
import com.rev.lms.course.model.CourseStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class CourseRepository {
    private static final String FIELDS = """
        class_id, `class`, class_category, teacher_id, description, lesson_count,
        duration_hours, start_date, end_date, created_at, created_by, updated_at,
        modified_by, course_status, level, published_at, instructor_display_name
        """;
    private static final String SELECT = "SELECT " + FIELDS + " FROM classes";
    private static final String SEARCH = """
         WHERE course_status = 'PUBLISHED'
         AND (:keyword = '' OR LOCATE(LOWER(:keyword), LOWER(`class`)) > 0
                       OR LOCATE(LOWER(:keyword), LOWER(COALESCE(description, ''))) > 0)
         AND (:category = '' OR class_category = :category)
         AND (:level = '' OR level = :level)
        """;
    private static final RowMapper<Course> MAPPER = (row, ignored) -> map(row);
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate named;

    public CourseRepository(JdbcTemplate jdbc, NamedParameterJdbcTemplate named) {
        this.jdbc = jdbc;
        this.named = named;
    }

    private static Course map(ResultSet row) throws SQLException {
        return new Course(row.getInt("class_id"), row.getString("class"), row.getString("class_category"),
                row.getInt("teacher_id"), row.getString("description"), row.getInt("lesson_count"),
                row.getInt("duration_hours"), row.getObject("start_date", LocalDate.class),
                row.getObject("end_date", LocalDate.class), row.getObject("created_at", LocalDate.class),
                row.getInt("created_by"), row.getObject("updated_at", LocalDate.class),
                row.getObject("modified_by", Integer.class), CourseStatus.valueOf(row.getString("course_status")),
                row.getString("level"), row.getObject("published_at", LocalDateTime.class),
                row.getString("instructor_display_name"));
    }

    public Optional<Course> find(int courseId) {
        return jdbc.query(SELECT + " WHERE class_id = ?", MAPPER, courseId).stream().findFirst();
    }

    public Optional<Course> lock(int courseId) {
        return jdbc.query(SELECT + " WHERE class_id = ? FOR UPDATE", MAPPER, courseId).stream().findFirst();
    }

    public List<Course> published() {
        return jdbc.query(SELECT + " WHERE course_status = 'PUBLISHED' ORDER BY class_id", MAPPER);
    }

    public List<Course> publishedOrArchived() {
        return jdbc.query(SELECT + " WHERE course_status IN ('PUBLISHED','ARCHIVED') ORDER BY class_id", MAPPER);
    }

    public List<Course> owned(int userId) {
        return jdbc.query(SELECT + " WHERE teacher_id = ? ORDER BY class_id", MAPPER, userId);
    }

    public List<Course> all() {
        return jdbc.query(SELECT + " ORDER BY class_id", MAPPER);
    }

    public List<String> categories() {
        return jdbc.queryForList("""
                SELECT DISTINCT class_category FROM classes WHERE course_status = 'PUBLISHED'
                ORDER BY class_category
                """, String.class);
    }

    public CoursePage search(String keyword, String category, String level, Sort sort, int page, int size) {
        var parameters = new MapSqlParameterSource().addValue("keyword", keyword)
                .addValue("category", category).addValue("level", level)
                .addValue("size", size).addValue("offset", (long) page * size);
        long count = named.queryForObject("SELECT COUNT(*) FROM classes" + SEARCH, parameters, Long.class);
        List<Course> result = named.query(SELECT + SEARCH + " ORDER BY " + sort.sql + ", class_id ASC LIMIT :size OFFSET :offset",
                parameters, MAPPER);
        return CoursePage.of(result, page, size, count);
    }

    public enum Sort {
        TITLE_ASC("`class` ASC"), TITLE_DESC("`class` DESC"),
        PUBLISHED_ASC("published_at ASC"), PUBLISHED_DESC("published_at DESC"),
        START_ASC("start_date ASC"), START_DESC("start_date DESC"),
        DURATION_ASC("duration_hours ASC"), DURATION_DESC("duration_hours DESC"),
        ID_ASC("class_id ASC"), ID_DESC("class_id DESC");

        private final String sql;
        Sort(String sql) { this.sql = sql; }
    }

    public int insert(CourseRequest request, int owner, String instructorName) {
        var values = parameters(request).addValue("owner", owner).addValue("instructorName", instructorName);
        var key = new GeneratedKeyHolder();
        named.update("""
            INSERT INTO classes (`class`, class_category, teacher_id, description, lesson_count,
                duration_hours, start_date, end_date, created_by, level, course_status, instructor_display_name)
            VALUES (:title, :category, :owner, :description, :lessons, :duration, :start,
                :end, :owner, :level, 'DRAFT', :instructorName)
            """, values, key, new String[]{"class_id"});
        return key.getKey().intValue();
    }

    public void update(int id, int actor, CourseRequest request) {
        named.update("""
            UPDATE classes SET `class` = :title, class_category = :category, description = :description,
                lesson_count = :lessons, duration_hours = :duration, start_date = :start,
                end_date = :end, level = :level, updated_at = CURRENT_DATE, modified_by = :actor
            WHERE class_id = :id
            """, parameters(request).addValue("id", id).addValue("actor", actor));
    }

    private static MapSqlParameterSource parameters(CourseRequest request) {
        return new MapSqlParameterSource().addValue("title", request.title().strip())
                .addValue("description", request.description()).addValue("category", request.category().strip())
                .addValue("lessons", request.lessonCount()).addValue("duration", request.durationHours())
                .addValue("start", request.startDate()).addValue("end", request.endDate())
                .addValue("level", request.level());
    }

    public void publish(int id, int actor) {
        jdbc.update("""
            UPDATE classes SET course_status = 'PUBLISHED', published_at = UTC_TIMESTAMP(6),
                updated_at = CURRENT_DATE, modified_by = ? WHERE class_id = ?
            """, actor, id);
    }

    public void archive(int id, int actor) {
        jdbc.update("""
            UPDATE classes SET course_status = 'ARCHIVED', updated_at = CURRENT_DATE,
                modified_by = ? WHERE class_id = ?
            """, actor, id);
    }
}
