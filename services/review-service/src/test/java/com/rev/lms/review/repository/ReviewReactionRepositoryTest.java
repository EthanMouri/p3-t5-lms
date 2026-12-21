package com.rev.lms.review.repository;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ReviewReactionRepositoryTest {
    @Test void readsAndWritesOnlyTheCurrentViewersReaction() {
        var jdbc=mock(JdbcTemplate.class);var repository=new ReviewReactionRepository(jdbc);
        when(jdbc.queryForList(anyString(),eq(String.class),eq(31),eq(2),eq(32))).thenReturn(List.of("LIKE"));
        assertEquals("LIKE",repository.find(31,2,32));assertNull(repository.find(31,2,33));
        repository.set(31,2,32,"DISLIKE");verify(jdbc).update(contains("ON DUPLICATE KEY UPDATE"),eq(31),eq(2),eq(32),eq("DISLIKE"));
        repository.clear(31,2);verify(jdbc).update(startsWith("DELETE"),eq(31),eq(2));
        repository.set(31,2,32,null);verify(jdbc).update(startsWith("DELETE"),eq(31),eq(2),eq(32));
    }
}
