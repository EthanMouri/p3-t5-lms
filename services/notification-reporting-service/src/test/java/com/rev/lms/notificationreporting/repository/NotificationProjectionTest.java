package com.rev.lms.notificationreporting.repository;
import java.sql.*;
import java.time.*;
import java.util.*;
import com.rev.lms.notificationreporting.dto.ReportSummaryResponse.AuditEvent;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class NotificationProjectionTest {
    @Test void writesAndReadsMembershipOwnershipAndActivity() throws Exception {
        var jdbc=mock(JdbcTemplate.class);var repository=new NotificationAudienceRepository(jdbc);
        when(jdbc.queryForList(contains("notification_course_members"),eq(Integer.class),eq(2))).thenReturn(List.of(31,32));
        assertEquals(List.of(31,32),repository.members(2));
        when(jdbc.queryForObject(contains("COUNT(*)"),eq(Long.class))).thenReturn(559L);assertEquals(559,repository.enrollmentCount());
        repository.confirm(2,31);verify(jdbc).update(contains("INSERT IGNORE INTO notification_course_members"),eq(2),eq(31));
        repository.reject(2,31);verify(jdbc).update(contains("DELETE FROM notification_course_members"),eq(2),eq(31));
        repository.recordCourse(2,11);verify(jdbc).update(contains("ON DUPLICATE KEY UPDATE"),eq(2),eq(11));
        when(jdbc.queryForList(contains("notification_course_owners"),eq(Integer.class),eq(2))).thenReturn(List.of(11));
        assertEquals(11,repository.owner(2));assertNull(repository.owner(3));
        var at=Instant.parse("2026-01-01T00:00:00Z");
        repository.recordActivity("event","ReviewCreated",at,"2",31);
        verify(jdbc).update(contains("report_event_activity"),eq("event"),eq("ReviewCreated"),eq(Timestamp.from(at)),eq("2"),eq(31));
        ResultSet rs=mock(ResultSet.class);when(rs.getTimestamp("occurred_at")).thenReturn(Timestamp.from(at));
        when(rs.getString("event_type")).thenReturn("ReviewCreated");when(rs.getString("record_id")).thenReturn("2");
        when(rs.getObject("actor_id",Integer.class)).thenReturn(31);
        when(jdbc.query(contains("report_event_activity"),org.mockito.ArgumentMatchers.<RowMapper<AuditEvent>>any())).thenAnswer(call->{
            RowMapper<AuditEvent> mapper=call.getArgument(1);return List.of(mapper.mapRow(rs,0));
        });
        var event=repository.activity().getFirst();assertEquals(at,event.occurredAt());assertEquals("ReviewCreated",event.action());assertEquals(31,event.actorId());
    }
}
