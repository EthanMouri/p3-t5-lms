package com.rev.lms.content.controller;
import com.rev.lms.content.repository.*;
import com.rev.lms.content.dto.response.ModuleItemSummary;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PublishedLessonCountControllerTest {
    @Test void countsOnlyPublishedLessonReferences() {
        var modules=mock(ModuleMongoRepository.class);
        var lessons=mock(LessonMongoRepository.class);
        var controller=new PublishedLessonCountController(modules,lessons);
        when(modules.findItems(2)).thenReturn(List.of(
            new ModuleItemSummary("one","mod","LESSON","lesson",null,0,"","",null),
            new ModuleItemSummary("two","mod","LESSON","lesson",null,1,"","",null),
            new ModuleItemSummary("three","mod","ASSESSMENT",null,10,2,"","",null),
            new ModuleItemSummary("four","mod","LESSON",null,null,3,"","",null)));
        when(lessons.findPublishedTitles(2,List.of("lesson"))).thenReturn(Map.of("lesson","Title"));
        assertEquals(Map.of(2,1),controller.counts(List.of(2,2)));
        assertEquals(Map.of(),controller.counts(List.of()));
        assertThrows(ResponseStatusException.class,()->controller.counts(List.of(0)));
        assertThrows(ResponseStatusException.class,()->controller.counts(Collections.nCopies(101,2)));
    }
}
