/**
 * Permission, active-attempt protection, and UUID checks around the real assessment authoring
 * service.
 */
package com.rev.lms_backend.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.rev.lms_backend.model.*;
import com.rev.lms_backend.repository.*;

import org.bson.Document;
import org.junit.jupiter.api.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.*;
import java.util.*;

class AssessmentAuthoringServiceTest {
    CourseAccessService access;
    ModuleSqlRepository modules;
    AssessmentSqlRepository sql;
    AssessmentContentRepository content;
    AssessmentAttemptRepository attempts;
    PlatformTransactionManager tx;
    AssessmentAuthoringService service;
    Principal p = () -> "teacher@example.com";

    @BeforeEach
    void setup() {
        access = mock(CourseAccessService.class);
        modules = mock(ModuleSqlRepository.class);
        sql = mock(AssessmentSqlRepository.class);
        content = mock(AssessmentContentRepository.class);
        attempts = mock(AssessmentAttemptRepository.class);
        tx = mock(PlatformTransactionManager.class);
        when(tx.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        service =
                new AssessmentAuthoringService(
                        access,
                        modules,
                        sql,
                        content,
                        attempts,
                        tx,
                        Clock.fixed(Instant.parse("2026-12-06T12:00:00Z"), ZoneOffset.UTC),
                        new AssessmentPublicationService(
                                Clock.fixed(
                                        Instant.parse("2026-12-06T12:00:00Z"), ZoneOffset.UTC)));
        Users teacher = new Users();
        teacher.setUserId(11);
        when(access.requireManager(p, 2)).thenReturn(teacher);
        when(sql.find(7))
                .thenReturn(
                        Optional.of(new AssessmentReference(7, 2, "module", "Quiz", "", false)));
    }

    @Test
    void courseDenialStopsDraftReads() {
        when(access.requireManager(p, 2))
                .thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN));
        assertThrows(ResponseStatusException.class, () -> service.editor(p, 7));
        verifyNoInteractions(content);
    }

    @Test
    void activeStudentPreventsAssessmentDeletion() {
        when(attempts.forAssessment(7)).thenReturn(List.of(new Document("status", "IN_PROGRESS")));
        assertThrows(ResponseStatusException.class, () -> service.delete(p, 7));
        verify(content, never()).replace(anyInt(), anyLong(), any());
        verify(sql, never()).archive(anyInt(), anyInt());
    }

    final Instant now = Instant.parse("2026-12-06T12:00:00Z");

    com.rev.lms_backend.dto.request.AssessmentSaveRequest input(
            String title, boolean publish, Instant due) {
        return input(title, publish, due, 1L);
    }

    com.rev.lms_backend.dto.request.AssessmentSaveRequest input(
            String title, boolean publish, Instant due, Long version) {
        var options =
                List.of(
                        new com.rev.lms_backend.dto.request.AssessmentOptionInput("a", "First"),
                        new com.rev.lms_backend.dto.request.AssessmentOptionInput("b", "Second"));
        var question =
                new com.rev.lms_backend.dto.request.AssessmentQuestionInput(
                        "q", "Choose", options, "a");
        return new com.rev.lms_backend.dto.request.AssessmentSaveRequest(
                title,
                "Description",
                now.minusSeconds(60),
                due,
                null,
                3,
                List.of(question),
                false,
                0,
                List.of(),
                publish,
                version);
    }

    Document storedPublished() {
        var publication = new AssessmentPublicationService(Clock.fixed(now, ZoneOffset.UTC));
        Document root =
                new Document("_id", UUID.randomUUID().toString())
                        .append("assessment_id", 7)
                        .append("class_id", 2)
                        .append("module_id", "module")
                        .append("version", 1)
                        .append("created_at", Date.from(now))
                        .append("created_by", 11);
        publication.setDraft(
                root,
                publication.configure(
                        input("Published quiz", true, now.plusSeconds(3600)), null, 11),
                true);
        when(content.find(7)).thenReturn(root);
        when(content.replace(eq(7), eq(1L), any())).thenReturn(true);
        return root;
    }

    @Test
    void draftSaveDoesNotReplaceTheSqlPublishedTitle() {
        storedPublished();
        var result = service.update(p, 7, input("Revised draft", false, now.plusSeconds(3600)));
        assertEquals("Draft changes", result.publicationStatus());
        verify(sql).update(7, "Published quiz", "Description", 11);
        verify(content)
                .replace(
                        eq(7),
                        eq(1L),
                        argThat(
                                next ->
                                        next.get("draft", Document.class)
                                                        .getString("assessment_name")
                                                        .equals("Revised draft")
                                                && next.get("published", Document.class)
                                                        .getString("assessment_name")
                                                        .equals("Published quiz")));
    }

    @Test
    void activeAttemptsBlockPublishingNewDatesButStillAllowSavingADraft() {
        storedPublished();
        when(attempts.forAssessment(7)).thenReturn(List.of(new Document("status", "IN_PROGRESS")));
        assertThrows(
                ResponseStatusException.class,
                () -> service.update(p, 7, input("Quiz", true, now.plusSeconds(7200))));
        verify(content, never()).replace(anyInt(), anyLong(), any());
        assertDoesNotThrow(() -> service.update(p, 7, input("Quiz", false, now.plusSeconds(7200))));
    }

    @Test
    void aConcurrentVersionChangePreventsTheSqlWrite() {
        storedPublished();
        when(content.replace(eq(7), eq(1L), any())).thenReturn(false);
        assertThrows(
                ResponseStatusException.class,
                () -> service.update(p, 7, input("Quiz", true, now.plusSeconds(3600))));
        verify(sql, never()).update(anyInt(), anyString(), anyString(), anyInt());
    }

    @Test
    void sqlFailureRestoresOnlyTheMongoVersionWrittenByThisSave() {
        Document before = storedPublished();
        doThrow(new IllegalStateException("SQL unavailable"))
                .when(sql)
                .update(anyInt(), anyString(), anyString(), anyInt());
        when(content.restore(7, 2L, before)).thenReturn(true);
        assertThrows(
                IllegalStateException.class,
                () -> service.update(p, 7, input("Quiz", true, now.plusSeconds(3600))));
        verify(content).restore(7, 2L, before);
    }

    @Test
    void originalSaveFailureIsPreservedWhenCompensationCannotRestore() {
        Document before = storedPublished();
        doThrow(new IllegalStateException("SQL unavailable"))
                .when(sql).update(anyInt(), anyString(), anyString(), anyInt());
        when(content.restore(7, 2L, before)).thenReturn(false);

        var failure = assertThrows(IllegalStateException.class,
                () -> service.update(p, 7,
                        input("Quiz", true, now.plusSeconds(3600))));

        assertEquals("SQL unavailable", failure.getMessage());
        assertEquals(0, failure.getSuppressed().length);
        verify(content).restore(7, 2L, before);
    }

    @Test
    void newEditorRequiresAnExistingModuleAndStartsWithAnEmptyDraft() {
        when(modules.findModule(2, "module"))
                .thenReturn(Optional.of(new com.rev.lms_backend.dto.response.ModuleSummary(
                        "module", "Unit 1", 0, List.of())));

        var editor = service.newEditor(p, 2, "module");

        assertEquals("Unit 1", editor.moduleName());
        assertEquals("Draft", editor.publicationStatus());
        assertFalse(editor.hasPublished());
        assertTrue(editor.fixedQuestions().isEmpty());
        assertTrue(editor.bankQuestions().isEmpty());

        when(modules.findModule(2, "missing")).thenReturn(Optional.empty());
        var error = assertThrows(ResponseStatusException.class,
                () -> service.newEditor(p, 2, "missing"));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    @Test
    void editorLoadsDraftAndReportsAnArchivedAssessmentAsMissing() {
        storedPublished();
        when(modules.findModule(2, "module"))
                .thenReturn(Optional.of(new com.rev.lms_backend.dto.response.ModuleSummary(
                        "module", "Unit 1", 0, List.of())));

        var editor = service.editor(p, 7);

        assertEquals("Published quiz", editor.assessment().title());
        assertEquals("Unit 1", editor.moduleName());
        assertEquals("Published", editor.publicationStatus());
        assertTrue(editor.hasPublished());

        when(sql.find(7))
                .thenReturn(Optional.of(
                        new AssessmentReference(7, 2, "module", "Quiz", "", true)));
        var error = assertThrows(ResponseStatusException.class, () -> service.editor(p, 7));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    @Test
    void editorUsesFallbackNameWhenItsModuleWasRemoved() {
        storedPublished();
        when(modules.findModule(2, "module")).thenReturn(Optional.empty());

        var editor = service.editor(p, 7);

        assertEquals("Module", editor.moduleName());
        assertTrue(editor.hasPublished());
    }

    @Test
    void editorReportsWhenNoPublishedSnapshotExists() {
        Document root=storedPublished();
        root.remove("published");
        when(modules.findModule(2,"module")).thenReturn(Optional.empty());

        var editor=service.editor(p,7);

        assertFalse(editor.hasPublished());
        assertEquals("Module",editor.moduleName());
    }

    @Test
    void summarySupportsLegacyRootsWithoutDraftWrappers() {
        Document legacy = new Document("assessment_id", 7)
                .append("class_id", 2)
                .append("module_id", "module")
                .append("assessment_name", "Legacy quiz")
                .append("description", "Description")
                .append("version", 1)
                .append("max_attempts", 2)
                .append("question_count", 1);

        var summary = service.summary(legacy);

        assertEquals(7, summary.id());
        assertEquals("Legacy quiz", summary.title());
        assertFalse(summary.archived());
        assertEquals(1, summary.version());
    }

    @Test
    void summaryReportsArchivedRootsAndMissingStoredContent() {
        Document archived=new Document("assessment_id",7)
                .append("class_id",2).append("module_id","module")
                .append("assessment_name","Archived").append("deleted_at",Date.from(now));
        assertTrue(service.summary(archived).archived());

        when(content.find(7)).thenReturn(null);
        assertEquals(HttpStatus.NOT_FOUND,assertThrows(ResponseStatusException.class,
                ()->service.stored(7)).getStatusCode());
    }

    @Test
    void createPersistsNewSqlIdentityAndMongoRoot() {
        when(modules.findModule(2, "module"))
                .thenReturn(Optional.of(new com.rev.lms_backend.dto.response.ModuleSummary(
                        "module", "Unit 1", 0, List.of())));
        when(sql.insert(2, "module", "New quiz", "Description", 11)).thenReturn(8);

        var summary = service.create(p, 2, "module",
                input("New quiz", false, now.plusSeconds(3600)));

        assertEquals(8, summary.id());
        assertEquals("New quiz", summary.title());
        verify(modules).lockCourse(2);
        verify(content).insert(any(Document.class));
    }

    @Test
    void createRejectsMissingModuleBeforeWritingAssessmentRows() {
        when(modules.findModule(2, "missing")).thenReturn(Optional.empty());

        var error = assertThrows(ResponseStatusException.class,
                () -> service.create(p, 2, "missing",
                        input("New quiz", false, now.plusSeconds(3600))));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(sql, never()).insert(anyInt(), anyString(), anyString(), anyString(), anyInt());
        verify(content, never()).insert(any(Document.class));
    }

    @Test
    void failedSqlCommitRemovesTheAssessmentDocumentCreatedByThatTransaction() {
        when(modules.findModule(2, "module"))
                .thenReturn(Optional.of(new com.rev.lms_backend.dto.response.ModuleSummary(
                        "module", "Unit 1", 0, List.of())));
        when(sql.insert(2, "module", "New quiz", "Description", 11)).thenReturn(8);
        doThrow(new IllegalStateException("SQL commit failed")).when(tx).commit(any());

        assertThrows(IllegalStateException.class,
                () -> service.create(p, 2, "module",
                        input("New quiz", true, now.plusSeconds(3600))));

        verify(content).insert(any(Document.class));
        verify(content).removeUncommitted(anyString());
    }

    @Test
    void cleanupFailureIsSuppressedWhenCreateCommitFails() {
        when(modules.findModule(2, "module"))
                .thenReturn(Optional.of(new com.rev.lms_backend.dto.response.ModuleSummary(
                        "module", "Unit 1", 0, List.of())));
        when(sql.insert(2, "module", "New quiz", "Description", 11)).thenReturn(8);
        doThrow(new IllegalStateException("SQL commit failed")).when(tx).commit(any());
        doThrow(new IllegalStateException("Mongo cleanup failed"))
                .when(content).removeUncommitted(anyString());

        var failure = assertThrows(IllegalStateException.class,
                () -> service.create(p, 2, "module",
                        input("New quiz", true, now.plusSeconds(3600))));

        assertEquals("SQL commit failed", failure.getMessage());
        assertEquals("Mongo cleanup failed", failure.getSuppressed()[0].getMessage());
    }

    @Test
    void updateRejectsMissingOrStaleVersionsAndArchivedAssessments() {
        var missingVersion = assertThrows(ResponseStatusException.class,
                () -> service.update(p, 7,
                        input("Quiz", false, now.plusSeconds(3600), null)));
        assertEquals(HttpStatus.BAD_REQUEST, missingVersion.getStatusCode());

        var invalidVersion=assertThrows(ResponseStatusException.class,
                ()->service.update(p,7,input("Quiz",false,now.plusSeconds(3600),0L)));
        assertEquals(HttpStatus.BAD_REQUEST,invalidVersion.getStatusCode());

        storedPublished();
        var staleVersion = assertThrows(ResponseStatusException.class,
                () -> service.update(p, 7,
                        input("Quiz", false, now.plusSeconds(3600), 2L)));
        assertEquals(HttpStatus.CONFLICT, staleVersion.getStatusCode());

        when(sql.find(7))
                .thenReturn(Optional.of(
                        new AssessmentReference(7, 2, "module", "Quiz", "", true)));
        var archived = assertThrows(ResponseStatusException.class,
                () -> service.update(p, 7, input("Quiz", false, now.plusSeconds(3600))));
        assertEquals(HttpStatus.NOT_FOUND, archived.getStatusCode());
    }

    @Test
    void publishWithUnchangedScheduleSucceedsWhileDraftChangesStaySeparate() {
        storedPublished();

        var result = service.update(p, 7,
                input("Published quiz", true, now.plusSeconds(3600)));

        assertEquals("Published", result.publicationStatus());
        verify(attempts, never()).forAssessment(7);
        verify(sql).update(7, "Published quiz", "Description", 11);
    }

    @Test
    void publishingAnAssessmentWithoutAnExistingSnapshotUsesTheNewConfiguration() {
        Document root=storedPublished();
        root.remove("published");
        when(content.replace(eq(7),eq(1L),any())).thenReturn(true);

        var result=service.update(p,7,input("First publication",true,now.plusSeconds(3600)));

        assertEquals("Published",result.publicationStatus());
        verify(attempts,never()).forAssessment(7);
        verify(sql).update(7,"First publication","Description",11);
    }

    @Test
    void deleteArchivesAssessmentAndReappliesItsModuleOrder() {
        storedPublished();
        when(modules.findItems(2))
                .thenReturn(List.of(
                        new com.rev.lms_backend.dto.response.ModuleItemSummary(
                                "assessment-row", "module", "assessment", null, 7, 0, "Quiz"),
                        new com.rev.lms_backend.dto.response.ModuleItemSummary(
                                "lesson-row", "module", "lesson", "lesson", null, 1, "Lesson")));

        service.delete(p, 7);

        verify(content).replace(eq(7), eq(1L), argThat(next -> next.containsKey("deleted_at")));
        verify(sql).archive(7, 11);
        verify(modules).setItemOrder(2, "module", List.of("assessment-row", "lesson-row"));
    }

    @Test
    void deletingArchivedAssessmentDoesNotTouchItsContent() {
        when(sql.find(7))
                .thenReturn(Optional.of(
                        new AssessmentReference(7, 2, "module", "Quiz", "", true)));

        assertDoesNotThrow(() -> service.delete(p, 7));

        verifyNoInteractions(content, attempts);
    }

    @Test
    void deleteReportsConflictWhenItsMongoCompareAndSetFails() {
        storedPublished();
        when(content.replace(eq(7),eq(1L),any())).thenReturn(false);

        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,
                ()->service.delete(p,7)).getStatusCode());

        verify(sql,never()).archive(anyInt(),anyInt());
        verify(content,never()).restore(anyInt(),anyLong(),any());
    }

    @Test
    void deleteRestoresMongoWhenSqlArchivingFails() {
        Document before = storedPublished();
        doThrow(new IllegalStateException("SQL unavailable")).when(sql).archive(7, 11);

        assertThrows(IllegalStateException.class, () -> service.delete(p, 7));

        verify(content).restore(7, 2L, before);
    }

    @Test
    void moveWithinModuleReordersOnlyTheExistingItemReferences() {
        when(modules.findModule(2, "module"))
                .thenReturn(Optional.of(new com.rev.lms_backend.dto.response.ModuleSummary(
                        "module", "Unit 1", 0, List.of())));
        when(modules.findItems(2))
                .thenReturn(List.of(
                        new com.rev.lms_backend.dto.response.ModuleItemSummary(
                                "lesson-row", "module", "lesson", "lesson", null, 0, "Lesson"),
                        new com.rev.lms_backend.dto.response.ModuleItemSummary(
                                "assessment-row", "module", "assessment", null, 7, 1, "Quiz")));

        service.move(p, 7, new com.rev.lms_backend.dto.request.AssessmentMoveRequest(
                "module", "module", 0));

        verify(modules).setItemOrder(2, "module", List.of("assessment-row", "lesson-row"));
        verify(content, never()).replace(anyInt(), anyLong(), any());
        verify(sql, never()).move(anyInt(), anyString(), anyInt());
    }

    @Test
    void moveToAnotherModulePreservesIdentityAndUpdatesBothOrders() {
        storedPublished();
        when(modules.findModule(2, "target"))
                .thenReturn(Optional.of(new com.rev.lms_backend.dto.response.ModuleSummary(
                        "target", "Unit 2", 1, List.of())));
        when(modules.findItems(2))
                .thenReturn(List.of(
                        new com.rev.lms_backend.dto.response.ModuleItemSummary(
                                "assessment-row", "module", "assessment", null, 7, 0, "Quiz"),
                        new com.rev.lms_backend.dto.response.ModuleItemSummary(
                                "target-lesson", "target", "lesson", "lesson", null, 0, "Lesson")));

        service.move(p, 7, new com.rev.lms_backend.dto.request.AssessmentMoveRequest(
                "module", "target", null));

        verify(content).replace(eq(7), eq(1L),
                argThat(next -> "target".equals(next.getString("module_id"))));
        verify(sql).move(7, "target", 11);
        verify(modules).setItemOrder(2, "module", List.of());
        verify(modules).setItemOrder(2, "target", List.of("target-lesson", "assessment-row"));
    }

    @Test
    void moveRejectsStaleSourceAndOutOfRangePosition() {
        var staleSource = assertThrows(ResponseStatusException.class,
                () -> service.move(p, 7,
                        new com.rev.lms_backend.dto.request.AssessmentMoveRequest(
                                "old-module", "module", null)));
        assertEquals(HttpStatus.CONFLICT, staleSource.getStatusCode());

        when(modules.findModule(2, "target"))
                .thenReturn(Optional.of(new com.rev.lms_backend.dto.response.ModuleSummary(
                        "target", "Unit 2", 1, List.of())));
        when(modules.findItems(2))
                .thenReturn(List.of(new com.rev.lms_backend.dto.response.ModuleItemSummary(
                        "assessment-row", "module", "assessment", null, 7, 0, "Quiz")));
        var invalidPosition = assertThrows(ResponseStatusException.class,
                () -> service.move(p, 7,
                        new com.rev.lms_backend.dto.request.AssessmentMoveRequest(
                                "module", "target", 1)));
        assertEquals(HttpStatus.BAD_REQUEST, invalidPosition.getStatusCode());
        verify(content, never()).replace(anyInt(), anyLong(), any());
    }

    @Test
    void moveRejectsAnArchivedAssessmentBeforeReadingModules() {
        when(sql.find(7)).thenReturn(Optional.of(
                new AssessmentReference(7,2,"module","Quiz","",true)));

        assertEquals(HttpStatus.NOT_FOUND,assertThrows(ResponseStatusException.class,
                ()->service.move(p,7,new com.rev.lms_backend.dto.request.AssessmentMoveRequest(
                        "module","module",null))).getStatusCode());

        verify(modules).lockCourse(2);
        verify(modules,never()).findModule(anyInt(),anyString());
        verify(modules,never()).findItems(anyInt());
    }

    @Test
    void moveValidatesDestinationAndAssessmentMembership() {
        when(modules.findModule(2, "missing")).thenReturn(Optional.empty());
        var missingDestination = assertThrows(ResponseStatusException.class,
                () -> service.move(p, 7,
                        new com.rev.lms_backend.dto.request.AssessmentMoveRequest(
                                "module", "missing", null)));
        assertEquals(HttpStatus.NOT_FOUND, missingDestination.getStatusCode());

        when(modules.findModule(2, "target"))
                .thenReturn(Optional.of(new com.rev.lms_backend.dto.response.ModuleSummary(
                        "target", "Unit 2", 1, List.of())));
        when(modules.findItems(2)).thenReturn(List.of());
        var missingItem = assertThrows(ResponseStatusException.class,
                () -> service.move(p, 7,
                        new com.rev.lms_backend.dto.request.AssessmentMoveRequest(
                                "module", "target", null)));
        assertEquals(HttpStatus.NOT_FOUND, missingItem.getStatusCode());
        verify(content, never()).replace(anyInt(), anyLong(), any());
    }

    @Test
    void moveWithinSameModuleAdjustsInsertionIndexAfterTheRemovedItem() {
        when(modules.findModule(2, "module"))
                .thenReturn(Optional.of(new com.rev.lms_backend.dto.response.ModuleSummary(
                        "module", "Unit 1", 0, List.of())));
        when(modules.findItems(2))
                .thenReturn(List.of(
                        new com.rev.lms_backend.dto.response.ModuleItemSummary(
                                "assessment-row", "module", "assessment", null, 7, 0, "Quiz"),
                        new com.rev.lms_backend.dto.response.ModuleItemSummary(
                                "lesson-a", "module", "lesson", "a", null, 1, "A"),
                        new com.rev.lms_backend.dto.response.ModuleItemSummary(
                                "lesson-b", "module", "lesson", "b", null, 2, "B")));

        service.move(p, 7, new com.rev.lms_backend.dto.request.AssessmentMoveRequest(
                "module", "module", 3));

        verify(modules).setItemOrder(2, "module",
                List.of("lesson-a", "lesson-b", "assessment-row"));
    }
}
