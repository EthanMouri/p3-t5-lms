/** Checks required content, UUID choices, and rejection of browser audit fields. */
package com.rev.lms_backend.utils;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class LessonContentValidatorTest {
    private Map<String,Object> valid(){return new HashMap<>(Map.of("name","  Variables  ","learningObjectives",List.of("Explain variables"),
        "description",Map.of("type","doc","content",List.of(Map.of("type","paragraph","content",List.of(Map.of("type","text","text","A variable stores a value.")))))));}
    @Test void trimsNameAndKeepsRichContent(){assertEquals("Variables",LessonContentValidator.validate(valid()).get("name"));}
    @Test void auditFieldsCannotBePartOfEditableContent(){var data=valid();data.put("created_by",999);assertThrows(IllegalArgumentException.class,()->LessonContentValidator.validate(data));}
    @Test void rejectsEmptyObjectives(){var data=valid();data.put("learningObjectives",List.of());assertThrows(IllegalArgumentException.class,()->LessonContentValidator.validate(data));}
    @Test void zeroQuestionsAreOmitted(){var data=valid();data.put("practiceQuestions",List.of());assertFalse(LessonContentValidator.validate(data).containsKey("practiceQuestions"));}
    @Test void rejectsNameBasedPracticeId(){var data=valid();data.put("practiceQuestions",List.of(Map.of("id","question-name","prompt","Question?","options",List.of(),"correctOptionId","answer")));assertThrows(IllegalArgumentException.class,()->LessonContentValidator.validate(data));}

    @Test void validatesRequiredContentAndNameBoundaries() {
        assertThrows(IllegalArgumentException.class, () -> LessonContentValidator.validate(null));
        var extra = valid();
        extra.put("created_at", "today");
        assertThrows(IllegalArgumentException.class, () -> LessonContentValidator.validate(extra));

        var blank = valid();
        blank.put("name", "  ");
        assertThrows(IllegalArgumentException.class, () -> LessonContentValidator.validate(blank));

        var tooLong = valid();
        tooLong.put("name", "x".repeat(256));
        assertThrows(IllegalArgumentException.class, () -> LessonContentValidator.validate(tooLong));

        var missingObjectives = valid();
        missingObjectives.remove("learningObjectives");
        assertThrows(IllegalArgumentException.class,
                () -> LessonContentValidator.validate(missingObjectives));

        var blankObjective = valid();
        blankObjective.put("learningObjectives", Arrays.asList("Objective", null));
        assertThrows(IllegalArgumentException.class,
                () -> LessonContentValidator.validate(blankObjective));
    }

    @Test void requiresMeaningfulDescriptionAndPracticeBeforeSolution() {
        var noDescription = valid();
        noDescription.put("description", Map.of("type", "doc"));
        assertThrows(IllegalArgumentException.class,
                () -> LessonContentValidator.validate(noDescription));

        var solutionOnly = valid();
        solutionOnly.put("practiceSolution", document("Answer"));
        assertThrows(IllegalArgumentException.class,
                () -> LessonContentValidator.validate(solutionOnly));

        var emptyOptionalSections = valid();
        emptyOptionalSections.put("realWorldExample", Map.of("type", "doc"));
        emptyOptionalSections.put("implementation", null);
        var result = LessonContentValidator.validate(emptyOptionalSections);
        assertFalse(result.containsKey("realWorldExample"));
        assertFalse(result.containsKey("implementation"));
        assertFalse(result.containsKey("practiceSolution"));
    }

    @Test void acceptsOnlyHttpsYoutubeVideosAndRemovesBlankUrls() {
        var blankVideo = valid();
        blankVideo.put("videoUrl", "  ");
        assertFalse(LessonContentValidator.validate(blankVideo).containsKey("videoUrl"));

        var validVideo = valid();
        validVideo.put("videoUrl", " https://youtu.be/abc ");
        assertEquals("https://youtu.be/abc",
                LessonContentValidator.validate(validVideo).get("videoUrl"));

        for (Object badUrl : List.of(
                "http://youtube.com/watch?v=abc",
                "https://example.com/video",
                "javascript:alert(1)",
                42)) {
            var invalid = valid();
            invalid.put("videoUrl", badUrl);
            assertThrows(IllegalArgumentException.class,
                    () -> LessonContentValidator.validate(invalid), badUrl.toString());
        }
    }

    @Test void validatesPracticeQuestionAndChoiceShapesAndUniqueIds() {
        var validQuestion = valid();
        validQuestion.put("practiceQuestions", List.of(question()));
        assertEquals(1, ((List<?>) LessonContentValidator.validate(validQuestion)
                .get("practiceQuestions")).size());

        List<Object> badQuestions = new ArrayList<>();
        badQuestions.add("not an object");
        var nonObject = valid();
        nonObject.put("practiceQuestions", badQuestions);
        assertThrows(IllegalArgumentException.class,
                () -> LessonContentValidator.validate(nonObject));

        var missingPrompt = valid();
        missingPrompt.put("practiceQuestions", List.of(Map.of(
                "id", "00000000-0000-0000-0000-000000000001",
                "options", List.of(),
                "correctOptionId", "missing")));
        assertThrows(IllegalArgumentException.class,
                () -> LessonContentValidator.validate(missingPrompt));

        var oneChoice = valid();
        oneChoice.put("practiceQuestions", List.of(Map.of(
                "id", "00000000-0000-0000-0000-000000000001",
                "prompt", "Question?",
                "options", List.of(Map.of(
                        "id", "00000000-0000-0000-0000-000000000002",
                        "text", "Only choice")),
                "correctOptionId", "00000000-0000-0000-0000-000000000002")));
        assertThrows(IllegalArgumentException.class,
                () -> LessonContentValidator.validate(oneChoice));

        var nonObjectOption = valid();
        nonObjectOption.put("practiceQuestions", List.of(Map.of(
                "id", "00000000-0000-0000-0000-000000000001",
                "prompt", "Question?",
                "options", List.of("not an object", "another"),
                "correctOptionId", "00000000-0000-0000-0000-000000000002")));
        assertThrows(IllegalArgumentException.class,
                () -> LessonContentValidator.validate(nonObjectOption));

        var duplicate = valid();
        duplicate.put("practiceQuestions", List.of(Map.of(
                "id", "00000000-0000-0000-0000-000000000001",
                "prompt", "Question?",
                "options", List.of(
                        Map.of("id", "00000000-0000-0000-0000-000000000002", "text", "A"),
                        Map.of("id", "00000000-0000-0000-0000-000000000001", "text", "B")),
                "correctOptionId", "00000000-0000-0000-0000-000000000002")));
        assertThrows(IllegalArgumentException.class,
                () -> LessonContentValidator.validate(duplicate));

        var wrongAnswer = valid();
        wrongAnswer.put("practiceQuestions", List.of(questionWithCorrectOption("not-present")));
        assertThrows(IllegalArgumentException.class,
                () -> LessonContentValidator.validate(wrongAnswer));
    }

    @Test void rejectsUnsupportedNodesAttributesMarksAndUnsafeLinks() {
        for (Map<String, ?> node : List.of(
                Map.of("type", "script"),
                Map.of("type", "paragraph", "attrs", "invalid"),
                Map.of("type", "paragraph", "attrs", Map.of("onerror", "alert(1)")),
                Map.of("type", "text", "text", "hello",
                        "marks", List.of(Map.of("type", "script"))),
                Map.of("type", "text", "text", "hello",
                        "marks", List.of(Map.of("type", "link", "attrs", Map.of("href", "javascript:alert(1)")))),
                Map.of("type", "image", "attrs", Map.of("src", "http://example.com/image.png")))) {
            var content = valid();
            content.put("description", Map.of("type", "doc", "content", List.of(node)));
            assertThrows(IllegalArgumentException.class,
                    () -> LessonContentValidator.validate(content), node.toString());
        }
    }

    @Test void rejectsInvalidDocumentRootsAndNonCanonicalPracticeIds() {
        var invalidRoot = valid();
        invalidRoot.put("description", Map.of("type", "paragraph", "content", List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> LessonContentValidator.validate(invalidRoot));

        var abbreviatedId = valid();
        abbreviatedId.put("practiceQuestions", List.of(Map.of(
                "id", "1-1-1-1-1",
                "prompt", "Question?",
                "options", List.of(
                        Map.of("id", "00000000-0000-0000-0000-000000000002", "text", "A"),
                        Map.of("id", "00000000-0000-0000-0000-000000000003", "text", "B")),
                "correctOptionId", "00000000-0000-0000-0000-000000000002")));
        assertThrows(IllegalArgumentException.class,
                () -> LessonContentValidator.validate(abbreviatedId));
    }

    @Test void validatesRichTextNestingAndNodeContents() {
        var missingText = valid();
        missingText.put("description", Map.of("type", "doc",
                "content", List.of(Map.of("type", "text"))));
        assertThrows(IllegalArgumentException.class,
                () -> LessonContentValidator.validate(missingText));

        var invalidChildren = valid();
        invalidChildren.put("description", Map.of("type", "doc",
                "content", "not a list"));
        assertThrows(IllegalArgumentException.class,
                () -> LessonContentValidator.validate(invalidChildren));

        Map<String, Object> deeplyNested = Map.of("type", "text", "text", "deep");
        for (int i = 0; i < 66; i++) {
            deeplyNested = Map.of("type", "paragraph", "content", List.of(deeplyNested));
        }
        var tooDeep = valid();
        tooDeep.put("description", Map.of("type", "doc", "content", List.of(deeplyNested)));
        assertThrows(IllegalArgumentException.class,
                () -> LessonContentValidator.validate(tooDeep));

        var blankQuestionText = valid();
        blankQuestionText.put("practiceQuestions", List.of(questionWithCorrectOption(
                "00000000-0000-0000-0000-000000000002", "  ")));
        assertThrows(IllegalArgumentException.class,
                () -> LessonContentValidator.validate(blankQuestionText));
    }

    @Test void acceptsSupportedRichTextNodesMarksAttributesAndOptionalSections() {
        Map<String, Object> linkedText = Map.of(
                "type", "text",
                "text", "Linked text",
                "marks", List.of(
                        Map.of("type", "bold"),
                        Map.of("type", "italic"),
                        Map.of("type", "underline"),
                        Map.of("type", "strike"),
                        Map.of("type", "code"),
                        Map.of("type", "link", "attrs", Map.of(
                                "href", "http://example.com",
                                "target", "_blank",
                                "rel", "noopener",
                                "class", "link"))));
        List<Map<String, Object>> nodes = new ArrayList<>();
        nodes.add(Map.of("type", "heading", "attrs", Map.of("level", 2, "textAlign", "center"),
                "content", List.of(linkedText)));
        nodes.add(paragraphNode("   "));
        nodes.add(Map.of("type", "image", "attrs", Map.of(
                "src", "https://example.com/image.png", "alt", "Image",
                "title", "Example", "width", 100, "height", 80)));
        nodes.add(Map.of("type", "codeBlock", "attrs", Map.of("language", "java"),
                "content", List.of(Map.of("type", "text", "text", "code"))));
        nodes.add(Map.of("type", "orderedList", "attrs", Map.of("start", 2),
                "content", List.of(Map.of("type", "listItem",
                        "content", List.of(paragraphNode("Item"))))));
        nodes.add(Map.of("type", "blockquote", "content", List.of(paragraphNode("Quote"))));
        nodes.add(Map.of("type", "horizontalRule"));
        nodes.add(Map.of("type", "hardBreak"));
        nodes.add(Map.of("type", "table", "content", List.of(
                Map.of("type", "tableRow", "content", List.of(
                        Map.of("type", "tableHeader", "attrs", Map.of(
                                "colspan", 1, "rowspan", 1, "colwidth", List.of(100))),
                        Map.of("type", "tableCell"))))));
        Map<String, Object> richDocument = Map.of("type", "doc", "content", nodes);
        var content = valid();
        content.put("description", richDocument);
        content.put("realWorldExample", document("Example"));
        content.put("implementation", document("Implementation"));
        content.put("practiceActivity", document("Activity"));
        content.put("practiceSolution", document("Solution"));
        content.put("videoUrl", "https://www.youtube.com/watch?v=example");

        var result = LessonContentValidator.validate(content);

        assertEquals(richDocument, result.get("description"));
        assertTrue(result.containsKey("practiceSolution"));
        assertEquals("https://www.youtube.com/watch?v=example", result.get("videoUrl"));
    }

    @Test void rejectsMalformedAndCredentialBearingWebUrls() {
        for (String url : List.of(
                "https://exa mple.com/image.png",
                "https://user:password@youtube.com/watch?v=example")) {
            var invalid = valid();
            invalid.put("videoUrl", url);
            assertThrows(IllegalArgumentException.class,
                    () -> LessonContentValidator.validate(invalid), url);
        }
    }

    @Test void rejectsEmptyRichTextAndNonListPracticeQuestions() {
        var emptyDocument = valid();
        emptyDocument.put("description", Map.of(
                "type", "doc",
                "content", List.of(paragraphNode("   "))));
        assertThrows(IllegalArgumentException.class,
                () -> LessonContentValidator.validate(emptyDocument));

        var malformedQuestions = valid();
        malformedQuestions.put("practiceQuestions", "not-a-list");
        assertThrows(IllegalArgumentException.class,
                () -> LessonContentValidator.validate(malformedQuestions));

        var malformedAttributes = valid();
        malformedAttributes.put("description", Map.of(
                "type", "doc",
                "content", List.of(Map.of(
                        "type", "paragraph",
                        "attrs", "invalid"))));
        assertThrows(IllegalArgumentException.class,
                () -> LessonContentValidator.validate(malformedAttributes));
    }

    private static Map<String, Object> document(String text) {
        return Map.of("type", "doc", "content", List.of(Map.of(
                "type", "paragraph",
                "content", List.of(Map.of("type", "text", "text", text)))));
    }

    private static Map<String, Object> paragraphNode(String text) {
        return Map.of("type", "paragraph",
                "content", List.of(Map.of("type", "text", "text", text)));
    }

    private static Map<String, Object> question() {
        return questionWithCorrectOption("00000000-0000-0000-0000-000000000002");
    }

    private static Map<String, Object> questionWithCorrectOption(String correctOptionId) {
        return questionWithCorrectOption(correctOptionId, "A choice");
    }

    private static Map<String, Object> questionWithCorrectOption(
            String correctOptionId, String optionText) {
        return Map.of(
                "id", "00000000-0000-0000-0000-000000000001",
                "prompt", "Question?",
                "options", List.of(
                        Map.of("id", "00000000-0000-0000-0000-000000000002", "text", optionText),
                        Map.of("id", "00000000-0000-0000-0000-000000000003", "text", "Other")),
                "correctOptionId", correctOptionId);
    }
}
