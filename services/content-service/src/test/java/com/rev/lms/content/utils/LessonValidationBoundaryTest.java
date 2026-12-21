package com.rev.lms.content.utils;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LessonValidationBoundaryTest {
    Map<String,Object> valid(){return new HashMap<>(Map.of("name","Lesson","learningObjectives",List.of("Learn"),"description",doc(Map.of("type","text","text","Explain"))));}
    Map<String,Object> doc(Map<String,Object> node){return Map.of("type","doc","content",List.of(node));}
    void rejects(String field,Object invalid){var data=valid();data.put(field,invalid);assertThrows(IllegalArgumentException.class,()->LessonContentValidator.validate(data));}
    @Test void requiredTypesAndOptionalSections(){
        rejects("name",42);rejects("name"," ");rejects("learningObjectives","Not a list");
        rejects("learningObjectives",List.of(" "));rejects("description","plain text");
        rejects("description",doc(Map.of("type","text","text",42)));rejects("description",doc(Map.of("type","text","text"," ")));
        var data=valid();data.put("videoUrl"," ");data.put("practiceQuestions",List.of());
        data.put("practiceActivity",Map.of("type","doc","content",List.of()));
        var result=LessonContentValidator.validate(data);
        assertFalse(result.containsKey("videoUrl"));assertFalse(result.containsKey("practiceQuestions"));assertFalse(result.containsKey("practiceActivity"));
        rejects("description",doc(Map.of("type","text","text","ok","marks","bad")));
        rejects("description",doc(Map.of("type","paragraph","content","bad")));
        rejects("description",doc(Map.of("type","paragraph","attrs","bad")));
        rejects("description",doc(Map.of("type","text","text","ok","marks",List.of(Map.of("type","link","attrs",Map.of("href","mailto:person@example.com"))))));
        rejects("description",doc(Map.of("type","image","attrs",Map.of("src","http://example.com/a.png"))));
        data=valid();data.put("description",doc(Map.of("type","image","attrs",Map.of("src","https://example.com/a.png"))));
        assertTrue(LessonContentValidator.validate(data).containsKey("description"));
        rejects("practiceQuestions",List.of("bad"));
        rejects("practiceQuestions",List.of(Map.of("id",UUID.randomUUID().toString(),"prompt","Question","options",List.of("bad","bad"))));
    }
}
