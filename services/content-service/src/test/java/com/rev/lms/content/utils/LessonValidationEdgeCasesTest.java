package com.rev.lms.content.utils;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LessonValidationEdgeCasesTest {
    private Map<String,Object> valid() {
        return new HashMap<>(Map.of("name", "Example", "learningObjectives", List.of("Learn"),
                "description", doc(Map.of("type", "text", "text", "Valid explanation"))));
    }

    private Map<String,Object> doc(Map<String,Object> node) {
        return Map.of("type", "doc", "content", List.of(node));
    }

    private void invalid(String field, Object value) {
        var data = valid();
        data.put(field, value);
        assertThrows(IllegalArgumentException.class, () -> LessonContentValidator.validate(data), field);
    }

    @Test void rejectsMissingContentUnknownFieldsAndRequiredValues() {
        assertThrows(IllegalArgumentException.class, () -> LessonContentValidator.validate(null));
        invalid("created_at", "yesterday");
        invalid("name", "x".repeat(256));
        invalid("learningObjectives", List.of());
        invalid("description", Map.of("type", "doc", "content", List.of()));
        invalid("description", Map.of("type", "paragraph", "content", List.of()));
        invalid("practiceSolution", doc(Map.of("type", "text", "text", "Solution without activity")));
    }

    @Test void rejectsUnapprovedVideoDomainsAndRelativeOrInvalidLinks() {
        for (String url : List.of("https://example.com/video", "//youtube.com/watch?v=1", "http://youtube.com/watch?v=1",
                "https://user:pass@youtube.com/video", "https://exa mple.com", "https://youtube.com/video")) {
            if (url.equals("https://youtube.com/video")) {
                var data=valid(); data.put("videoUrl",url);
                assertEquals(url,LessonContentValidator.validate(data).get("videoUrl"));
            } else invalid("videoUrl",url);
        }
        for (String url : List.of("ftp://example.com/file", "//example.com/path", "https://user@host.example/path")) {
            invalid("description", doc(Map.of("type","text","text","Link",
                    "marks",List.of(Map.of("type","link","attrs",Map.of("href",url))))));
        }
    }

    @Test void rejectsInvalidAttributesUnsupportedMarksAndExcessiveNesting() {
        invalid("description",doc(Map.of("type","script")));
        invalid("description",doc(Map.of("type","paragraph","attrs",Map.of("onerror","invalid"))));
        invalid("description",doc(Map.of("type","text","text","Text","marks",List.of(Map.of("type","unknown")))));
        Map<String,Object> nested=Map.of("type","text","text","Deep");
        for (int i=0;i<65;i++) nested=Map.of("type","paragraph","content",List.of(nested));
        invalid("description",doc(nested));
    }

    @Test void enforcesCanonicalUniqueQuestionAndChoiceIdsAndAnswer() {
        String q=UUID.randomUUID().toString(), a=UUID.randomUUID().toString(), b=UUID.randomUUID().toString();
        List<Map<String,String>> choices=List.of(Map.of("id",a,"text","A"),Map.of("id",b,"text","B"));
        var good=Map.of("id",q,"prompt","Question","options",choices,"correctOptionId",a);
        var data=valid(); data.put("practiceQuestions",List.of(good));
        assertEquals(List.of(good),LessonContentValidator.validate(data).get("practiceQuestions"));
        invalid("practiceQuestions",List.of(Map.of("id",q,"prompt","Question","options",List.of(choices.get(0)),"correctOptionId",a)));
        invalid("practiceQuestions",List.of(Map.of("id",q,"prompt","Question","options",choices,"correctOptionId",q)));
        invalid("practiceQuestions",List.of(Map.of("id","1-1-1-1-1","prompt","Question","options",choices,"correctOptionId",a)));
        invalid("practiceQuestions",List.of(Map.of("id",a,"prompt","Question","options",choices,"correctOptionId",a)));
    }
}
