/**
 * Publication isolates draft edits and random draws; question ownership is enforced server-side.
 */
package com.rev.lms.enrollmentassessment.service;

import static org.junit.jupiter.api.Assertions.*;

import com.rev.lms.enrollmentassessment.dto.request.*;
import com.rev.lms.enrollmentassessment.utils.AssessmentQuestionSelector;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.*;
import java.util.*;

class AssessmentPublicationServiceTest {
    final Instant now = Instant.parse("2026-12-06T12:00:00Z");
    final AssessmentPublicationService service =
            new AssessmentPublicationService(Clock.fixed(now, ZoneOffset.UTC));

    AssessmentQuestionInput question(String id) {
        return new AssessmentQuestionInput(
                id,
                "Choose one",
                List.of(
                        new AssessmentOptionInput("a", "First"),
                        new AssessmentOptionInput("b", "Second")),
                "a");
    }

    AssessmentSaveRequest input(
            List<AssessmentQuestionInput> fixed,
            boolean enabled,
            int draw,
            List<AssessmentQuestionInput> bank,
            boolean publish) {
        return new AssessmentSaveRequest(
                "Quiz",
                "Description",
                now,
                now.plusSeconds(3600),
                null,
                3,
                fixed,
                enabled,
                draw,
                bank,
                publish,
                1L);
    }

    @Test
    void eachAssessmentAllocatesItsOwnQuestionAndChoiceUUIDs() {
        var q = question("copied-id");
        Document one = service.configure(input(List.of(q), false, 0, List.of(), true), null, 11),
                two = service.configure(input(List.of(q), false, 0, List.of(), true), null, 11);
        Document a = service.fixed(one).getFirst(), b = service.fixed(two).getFirst();
        assertNotEquals(a.getString("id"), b.getString("id"));
        assertNotEquals(
                a.getList("options", Document.class).getFirst().getString("id"),
                b.getList("options", Document.class).getFirst().getString("id"));
        assertDoesNotThrow(() -> UUID.fromString(a.getString("id")));
    }

    @Test
    void draftDoesNotChangeThePublishedSnapshot() {
        Document root =
                new Document("assessment_id", 7)
                        .append("class_id", 2)
                        .append("module_id", "module")
                        .append("version", 1);
        Document published =
                service.configure(
                        input(List.of(question("q")), false, 0, List.of(), true), null, 11);
        service.setDraft(root, published, true);
        assertEquals("Published", service.status(root));
        Document draft = Document.parse(published.toJson());
        draft.put("assessment_name", "Edited name");
        service.setDraft(root, draft, false);
        assertEquals("Draft changes", service.status(root));
        assertEquals("Quiz", service.published(root).getString("assessment_name"));
        service.setDraft(root, draft, true);
        assertEquals("Published", service.status(root));
        assertEquals("Edited name", service.published(root).getString("assessment_name"));
    }

    @Test
    void unpublishedDraftCannotBecomeAStudentConfiguration() {
        Document root =
                new Document("draft", new Document("assessment_name", "Draft"))
                        .append("published", null);
        assertEquals("Draft", service.status(root));
        assertThrows(ResponseStatusException.class, () -> service.published(root));
    }

    @Test
    void fixedQuestionsAlwaysStayFirstAndTheBankDrawHasNoDuplicates() {
        Document config =
                new Document("fixed_questions", List.of(new Document("id", "fixed")))
                        .append("bank_enabled", true)
                        .append("bank_draw_count", 2)
                        .append(
                                "bank_questions",
                                List.of(
                                        new Document("id", "one"),
                                        new Document("id", "two"),
                                        new Document("id", "three")));
        Set<List<String>> forms = new HashSet<>();
        for (int i = 0; i < 30; i++) {
            var ids =
                    AssessmentQuestionSelector.select(config, new Random(i)).stream()
                            .map(q -> q.getString("id"))
                            .toList();
            assertEquals(3, ids.size());
            assertEquals("fixed", ids.getFirst());
            assertEquals(3, new HashSet<>(ids).size());
            forms.add(ids);
        }
        assertTrue(forms.size() > 1);
    }

    @Test
    void standardTestsKeepTheSameOrderForEveryStudent() {
        Document config =
                new Document(
                                "fixed_questions",
                                List.of(new Document("id", "one"), new Document("id", "two")))
                        .append("bank_enabled", false);
        for (int i = 0; i < 10; i++)
            assertEquals(
                    List.of("one", "two"),
                    AssessmentQuestionSelector.select(config, new Random(i)).stream()
                            .map(q -> q.getString("id"))
                            .toList());
    }

    @Test
    void drawCannotExceedThisAssessmentsBank() {
        assertThrows(
                ResponseStatusException.class,
                () ->
                        service.configure(
                                input(List.of(), true, 2, List.of(question("one")), true),
                                null,
                                11));
    }

    @Test
    void selectorRejectsDrawCountsOutsideTheAvailableBank() {
        Document noDraw = new Document("fixed_questions", List.of())
                                .append("bank_enabled", true)
                                .append("bank_draw_count", 0)
                                .append("bank_questions", List.of());
        assertThrows(IllegalArgumentException.class,
                                () -> AssessmentQuestionSelector.select(noDraw, new Random(1)));

        Document tooMany = new Document("fixed_questions", List.of())
                                .append("bank_enabled", true)
                                .append("bank_draw_count", 2)
                                .append("bank_questions", List.of(new Document("id", "one")));
        assertThrows(IllegalArgumentException.class,
                                () -> AssessmentQuestionSelector.select(tooMany, new Random(1)));
    }

    @Test
    void enabledBankDrawAndPositiveTimeLimitProduceTheRequestedQuestionCount() {
        Document config = service.configure(
                request("Quiz", now, now.plusSeconds(60), 30, 2,
                        List.of(), true, 1, List.of(question("bank")), true),
                null,
                11);

        assertEquals(1, config.getInteger("question_count"));
        assertEquals(30, config.getInteger("time_limit_minutes"));
        assertTrue(config.getBoolean("bank_enabled"));
        assertEquals(1, config.getInteger("bank_draw_count"));
    }

    @Test
    void incompleteEmptyQuestionDraftCanBeSavedButNotPublished() {
        var blank =
                new AssessmentQuestionInput(
                        "temporary",
                        "",
                        List.of(
                                new AssessmentOptionInput("a", ""),
                                new AssessmentOptionInput("b", "")),
                        "a");
        assertDoesNotThrow(
                () ->
                        service.configure(
                                input(List.of(blank), false, 0, List.of(), false), null, 11));
        assertThrows(
                ResponseStatusException.class,
                () ->
                        service.configure(
                                input(List.of(blank), false, 0, List.of(), true), null, 11));
    }

    @Test
    void choicesAreNotArtificiallyLimitedToEight() {
        List<AssessmentOptionInput> choices = new ArrayList<>();
        for (int i = 0; i < 12; i++) choices.add(new AssessmentOptionInput("c" + i, "Choice " + i));
        assertEquals(
                12,
                service.fixed(
                                service.configure(
                                        input(
                                                List.of(
                                                        new AssessmentQuestionInput(
                                                                "q", "Pick", choices, "c9")),
                                                false,
                                                0,
                                                List.of(),
                                                true),
                                        null,
                                        11))
                        .getFirst()
                        .getList("options", Document.class)
                        .size());
    }

    @Test
    void unchangedDraftRetainsQuestionAuditAndDoesNotCreateDraftChanges() {
        Document config =
                service.configure(
                        input(List.of(question("q")), false, 0, List.of(), true), null, 11);
        Document first = service.fixed(config).getFirst();
        Date older = Date.from(now.minusSeconds(600));
        first.put("created_at", older);
        first.put("modified_at", older);
        var options =
                first.getList("options", Document.class).stream()
                        .map(
                                o ->
                                        new AssessmentOptionInput(
                                                o.getString("id"), o.getString("label")))
                        .toList();
        var same =
                new AssessmentQuestionInput(
                        first.getString("id"),
                        first.getString("prompt"),
                        options,
                        first.getString("correct_option_id"));
        Document saved =
                service.configure(input(List.of(same), false, 0, List.of(), false), config, 11);
        assertEquals(config, saved);
        assertEquals(older, service.fixed(saved).getFirst().getDate("modified_at"));
        Document root = new Document("version", 1);
        service.setDraft(root, config, true);
        service.setDraft(root, saved, false);
        assertEquals("Published", service.status(root));
    }

    @Test
    void editingOwnedQuestionRetainsItsIdentityButNewChoicesGetFreshUUIDs() {
        Document config =
                service.configure(
                        input(List.of(question("q")), false, 0, List.of(), true), null, 11);
        Document old = service.fixed(config).getFirst();
        var options = old.getList("options", Document.class);
        String retained = options.getFirst().getString("id");
        var changed =
                new AssessmentQuestionInput(
                        old.getString("id"),
                        "Revised prompt",
                        List.of(
                                new AssessmentOptionInput(retained, "Same choice"),
                                new AssessmentOptionInput("new-temporary", "Another choice")),
                        "new-temporary");
        Document saved =
                service.fixed(
                                service.configure(
                                        input(List.of(changed), false, 0, List.of(), true),
                                        config,
                                        11))
                        .getFirst();
        assertEquals(old.getString("id"), saved.getString("id"));
        assertEquals(retained, saved.getList("options", Document.class).getFirst().getString("id"));
        assertNotEquals("new-temporary", saved.getString("correct_option_id"));
        assertDoesNotThrow(() -> UUID.fromString(saved.getString("correct_option_id")));
    }

    @Test
    void anAttemptDrawIsAnIndependentCopyOfThePublishedQuestion() {
        Document config =
                new Document(
                                "fixed_questions",
                                List.of(new Document("id", "q").append("prompt", "Original")))
                        .append("bank_enabled", false);
        var snapshot = AssessmentQuestionSelector.select(config, new Random(1));
        service.fixed(config).getFirst().put("prompt", "Edited later");
        assertEquals("Original", snapshot.getFirst().getString("prompt"));
    }

    @Test
    void publishRequiresValidTitleScheduleTimeLimitAndAttemptAllowance() {
        assertThrows(ResponseStatusException.class,
                () -> service.configure(request(" ", now, now.plusSeconds(60), null, 3,
                        List.of(question("q")), false, 0, List.of(), true), null, 11));
        assertThrows(ResponseStatusException.class,
                () -> service.configure(request("x".repeat(256), now, now.plusSeconds(60), null, 3,
                        List.of(question("q")), false, 0, List.of(), true), null, 11));
        assertThrows(ResponseStatusException.class,
                () -> service.configure(request("Quiz", now, now, null, 3,
                        List.of(question("q")), false, 0, List.of(), true), null, 11));
        assertThrows(ResponseStatusException.class,
                () -> service.configure(request("Quiz", now, now.plusSeconds(60), 0, 3,
                        List.of(question("q")), false, 0, List.of(), true), null, 11));
        assertThrows(ResponseStatusException.class,
                () -> service.configure(request("Quiz", now, now.plusSeconds(60), null, 0,
                        List.of(question("q")), false, 0, List.of(), true), null, 11));
        assertThrows(ResponseStatusException.class,
                () -> service.configure(request("Quiz", null, now.plusSeconds(60), null, 3,
                        List.of(question("q")), false, 0, List.of(), true), null, 11));
        assertThrows(ResponseStatusException.class,
                () -> service.configure(request("Quiz", now, null, null, 3,
                        List.of(question("q")), false, 0, List.of(), true), null, 11));
        assertThrows(ResponseStatusException.class,
                () -> service.configure(request("Quiz", now, now.plusSeconds(60), null, null,
                        List.of(question("q")), false, 0, List.of(), true), null, 11));
    }

    @Test
    void normalizingQuestionsRejectsNullDuplicatesInvalidChoicesAndMissingCorrectAnswers() {
        assertThrows(ResponseStatusException.class,
                () -> service.configure(input(Arrays.asList((AssessmentQuestionInput) null),
                        false, 0, List.of(), false), null, 11));
        assertThrows(ResponseStatusException.class,
                () -> service.configure(input(List.of(question("same"), question("same")),
                        false, 0, List.of(), false), null, 11));
        assertThrows(ResponseStatusException.class,
                () -> service.configure(input(List.of(new AssessmentQuestionInput(
                        "q", "Question", List.of(
                                new AssessmentOptionInput("same", "A"),
                                new AssessmentOptionInput("same", "B")), "same")),
                        false, 0, List.of(), false), null, 11));
        assertThrows(ResponseStatusException.class,
                () -> service.configure(input(List.of(new AssessmentQuestionInput(
                        "q", "Question", List.of(
                                new AssessmentOptionInput("a", "A"),
                                new AssessmentOptionInput("b", "B")), "missing")),
                        false, 0, List.of(), false), null, 11));
        assertThrows(ResponseStatusException.class,
                () -> service.configure(input(List.of(new AssessmentQuestionInput(
                        "q", "Question", null, "a")),
                        false, 0, List.of(), false), null, 11));
        assertThrows(ResponseStatusException.class,
                () -> service.configure(input(List.of(new AssessmentQuestionInput(
                        "q", "Question", Arrays.asList(null,
                                new AssessmentOptionInput("b", "B")), "b")),
                        false, 0, List.of(), false), null, 11));
        assertThrows(ResponseStatusException.class,
                () -> service.configure(input(List.of(new AssessmentQuestionInput(
                        "q", "Question", List.of(
                                new AssessmentOptionInput(null, "A"),
                                new AssessmentOptionInput("b", "B")), "b")),
                        false, 0, List.of(), false), null, 11));
    }

    @Test
    void choiceAndAnswerOnlyEditsUpdateQuestionAuditMetadata() {
        Document original = service.configure(
                input(List.of(question("q")), false, 0, List.of(), true), null, 11);
        Document old = service.fixed(original).getFirst();
        List<Document> oldOptions = old.getList("options", Document.class);
        var samePromptChangedChoice = new AssessmentQuestionInput(
                old.getString("id"),
                old.getString("prompt"),
                List.of(
                        new AssessmentOptionInput(
                                oldOptions.getFirst().getString("id"), "Reworded choice"),
                        new AssessmentOptionInput(
                                oldOptions.get(1).getString("id"), oldOptions.get(1).getString("label"))),
                old.getString("correct_option_id"));
        Document changedOptions = service.configure(
                input(List.of(samePromptChangedChoice), false, 0, List.of(), false),
                original, 12);
        assertEquals(12, service.fixed(changedOptions).getFirst().getInteger("modified_by"));

        var sameQuestionChangedAnswer = new AssessmentQuestionInput(
                old.getString("id"),
                old.getString("prompt"),
                oldOptions.stream()
                        .map(option -> new AssessmentOptionInput(
                                option.getString("id"), option.getString("label")))
                        .toList(),
                oldOptions.get(1).getString("id"));
        Document changedAnswer = service.configure(
                input(List.of(sameQuestionChangedAnswer), false, 0, List.of(), false),
                original, 13);
        assertEquals(13, service.fixed(changedAnswer).getFirst().getInteger("modified_by"));
    }

    @Test
    void bankDrawAndPublishedQuestionCountMustStayWithinAvailableQuestions() {
        assertThrows(ResponseStatusException.class,
                () -> service.configure(input(List.of(), true, 0,
                        List.of(question("q")), true), null, 11));
        assertThrows(ResponseStatusException.class,
                () -> service.configure(input(List.of(), false, -1,
                        List.of(question("q")), false), null, 11));
        assertThrows(ResponseStatusException.class,
                () -> service.configure(input(List.of(), false, 2,
                        List.of(question("q")), false), null, 11));
        assertThrows(ResponseStatusException.class,
                () -> service.configure(input(List.of(), false, 0,
                        List.of(), true), null, 11));
    }

    @Test
    void publishedConfigurationCarriesRootIdentityAndFallsBackToRootVersion() {
        Document root = new Document("_id", "root")
                .append("assessment_id", 7)
                .append("class_id", 2)
                .append("module_id", "module")
                .append("version", 5)
                .append("publication_status", "Published");
        Document config = service.configure(
                input(List.of(question("q")), false, 0, List.of(), true), null, 11);
        root.put("published", config);

        Document published = service.published(root);

        assertEquals(7, published.getInteger("assessment_id"));
        assertEquals("root", published.getString("_id"));
        assertEquals(5L, published.getLong("version"));
        assertEquals("Published", published.getString("publication_status"));
        assertFalse(service.metadata(config).containsKey("fixed_questions"));
    }

    @Test
    void nullDraftCollectionsAndQuestionIdsAreNormalizedWithoutInventingPublications() {
        var emptyDraft = new AssessmentSaveRequest(
                "Quiz", null, now, now.plusSeconds(60), null, 3,
                null, false, null, null, false, null);
        Document empty = service.configure(emptyDraft, null, 11);
        assertEquals("", empty.getString("description"));
        assertTrue(service.fixed(empty).isEmpty());
        assertTrue(service.bank(empty).isEmpty());

        var questionWithoutId = new AssessmentQuestionInput(
                null, "Prompt",
                List.of(new AssessmentOptionInput("temporary-a", "A"),
                        new AssessmentOptionInput("temporary-b", "B")),
                "temporary-a");
        Document normalized = service.configure(
                input(List.of(questionWithoutId), false, 0, null, false), null, 11);
        assertDoesNotThrow(() -> UUID.fromString(service.fixed(normalized).getFirst().getString("id")));
        assertDoesNotThrow(() -> UUID.fromString(service.fixed(normalized).getFirst()
                .getList("options", Document.class).getFirst().getString("id")));

        Document withoutStatus = new Document("version", 4);
        assertEquals("Published", service.status(withoutStatus));
        Document publishedRoot = new Document("assessment_id", 9)
                .append("version", 4)
                .append("published_version", 7L)
                .append("published", normalized);
        assertEquals(7L, service.published(publishedRoot).getLong("version"));
    }

    private AssessmentSaveRequest request(
            String title, Instant start, Instant due, Integer limit, Integer attempts,
            List<AssessmentQuestionInput> fixed, boolean enabled, int draw,
            List<AssessmentQuestionInput> bank, boolean publish) {
        return new AssessmentSaveRequest(
                title, "Description", start, due, limit, attempts, fixed,
                enabled, draw, bank, publish, 1L);
    }
}
