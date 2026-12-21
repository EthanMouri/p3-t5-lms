package com.rev.lms.enrollmentassessment.repository;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="RUN_ENROLLMENT_DATABASE_TESTS",matches="true")
class SqlDocumentMappingTest {
    @Test void decodesNestedDatesNullsAndNumericIdentifiersUsingRealJdbc(){
        String url=Objects.requireNonNull(System.getenv("ENROLLMENT_TEST_DATABASE_URL"));
        assertFalse(url.contains(":3307/"));
        var jdbc=new JdbcTemplate(new DriverManagerDataSource(url,"enrollment_assessment_service",Objects.requireNonNull(System.getenv("ENROLLMENT_TEST_DATABASE_PASSWORD"))));
        var row=SqlDocuments.read(jdbc,"""
            SELECT CAST(8 AS SIGNED) AS assessment_id, CAST(2 AS SIGNED) AS version,
            CAST(3 AS SIGNED) AS answer_revision,
            CAST(NULL AS DATETIME) AS deleted_at,
            CAST('2026-12-20 12:00:00' AS DATETIME) AS created_at,
            JSON_OBJECT('due_by','2026-12-20T12:00:00Z','bad_at','not-a-date','items',
                JSON_ARRAY(JSON_OBJECT('created_at','2026-12-20T12:00:00Z'), 'keep', 1)) AS draft,
            CAST(NULL AS JSON) AS published
            """).getFirst();
        assertEquals(8,row.getInteger("assessment_id"));assertEquals(2L,((Number)row.get("version")).longValue());
        assertEquals(3L,((Number)row.get("answer_revision")).longValue());assertNull(row.get("deleted_at"));assertNull(row.get("published"));
        assertEquals(Instant.parse("2026-12-20T12:00:00Z"),row.getDate("created_at").toInstant());
        var draft=row.get("draft",Document.class);
        assertEquals(Instant.parse("2026-12-20T12:00:00Z"),draft.getDate("due_by").toInstant());
        assertEquals("not-a-date",draft.getString("bad_at"));
        assertEquals("keep",((List<?>)draft.get("items")).get(1));
        assertEquals(Instant.parse("2026-12-20T12:00:00Z"),((Document)((List<?>)draft.get("items")).getFirst()).getDate("created_at").toInstant());
    }
}
