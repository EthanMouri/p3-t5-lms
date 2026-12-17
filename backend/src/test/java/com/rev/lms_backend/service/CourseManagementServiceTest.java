/** Checks ownership, valid orders, empty-module protection, and recoverable moves/deletes. */
package com.rev.lms_backend.service;

import com.rev.lms_backend.dto.response.*;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.repository.*;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.server.ResponseStatusException;
import java.security.Principal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CourseManagementServiceTest {
    static final String A="dc20fddb-b01e-444a-9f83-5e98558463c5", B="ef448b85-6107-43f0-b779-6f429f089532";
    static final String L="d0ee025f-a0ab-484b-aa25-cbc28e6249c2", I="19d642c5-2185-4dc2-9f61-6b7f9f4f7e2a", J="93c9087d-a4b1-4fde-bd03-557461b15b85";
    CourseAccessService access; ModuleSqlRepository sql; LessonMongoRepository mongo;
    PlatformTransactionManager transactions; CourseManagementService service;
    Principal teacher=()->"teacher@example.com";
    Document before;
    @BeforeEach void setup() {
        access=mock(CourseAccessService.class);sql=mock(ModuleSqlRepository.class);mongo=mock(LessonMongoRepository.class);
        transactions=mock(PlatformTransactionManager.class);
        when(transactions.getTransaction(any(TransactionDefinition.class))).thenReturn(new SimpleTransactionStatus());
        service=new CourseManagementService(access,sql,mongo,transactions);
        Users author=new Users();author.setUserId(1);when(access.requireManager(teacher,2)).thenReturn(author);
        when(sql.findModule(2,A)).thenReturn(Optional.of(new ModuleSummary(A,"Basics",0,List.of())));
        when(sql.findModule(2,B)).thenReturn(Optional.of(new ModuleSummary(B,"Next",1,List.of())));
        when(sql.findModules(2)).thenReturn(List.of(new ModuleSummary(A,"Basics",0,List.of()),new ModuleSummary(B,"Next",1,List.of())));
        when(sql.findLessonModule(2,L)).thenReturn(Optional.of(A));
        when(sql.findItems(2)).thenReturn(List.of(new ModuleItemSummary(I,A,"lesson",L,null,0,null),new ModuleItemSummary(J,A,"assessment",null,7,1,"Quiz")));
        before=new Document("_id",L).append("version",3).append("module_id",A).append("draft",new Document("name","Unpublished edits")).append("published",new Document("name","Original"));
        when(mongo.findForChange(2,L)).thenReturn(before);
        when(mongo.restoreAfterSqlFailure(eq(2),eq(L),eq(4L),same(before))).thenReturn(true);
    }
    @Test void deniedManagerCannotTouchAnyStore() {
        when(access.requireManager(teacher,2)).thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN));
        assertThrows(ResponseStatusException.class,()->service.createModule(teacher,2,"New"));
        assertThrows(ResponseStatusException.class,()->service.renameModule(teacher,2,A,"New"));
        assertThrows(ResponseStatusException.class,()->service.deleteModule(teacher,2,A));
        assertThrows(ResponseStatusException.class,()->service.reorderModules(teacher,2,List.of(B,A)));
        assertThrows(ResponseStatusException.class,()->service.reorderItems(teacher,2,A,List.of(J,I)));
        assertThrows(ResponseStatusException.class,()->service.moveLesson(teacher,2,L,A,B,null));
        assertThrows(ResponseStatusException.class,()->service.deleteLesson(teacher,2,L));
        verifyNoInteractions(sql,mongo,transactions);
    }
    @Test void renameUsesTheExistingIdAndTrimmedDisplayName() {
        service.renameModule(teacher,2,A,"  New name  ");verify(sql).renameModule(2,A,"New name");verifyNoInteractions(mongo);
    }
    @Test void canonicalUppercaseUuidPassesFormatValidationButStillUsesCourseScopedLookup() {
        assertEquals(HttpStatus.NOT_FOUND,assertThrows(ResponseStatusException.class,
            ()->service.renameModule(teacher,2,A.toUpperCase(Locale.ROOT),"Renamed")).getStatusCode());
        verify(sql,never()).renameModule(anyInt(),anyString(),anyString());
    }
    @Test void creationUsesAFreshUuidInsteadOfDerivingIdentityFromTheName() {
        when(sql.findModule(eq(2),anyString())).thenAnswer(call->Optional.of(new ModuleSummary(call.getArgument(1),"Basics",2,List.of())));
        var created=service.createModule(teacher,2,"Basics");
        assertEquals(UUID.fromString(created.id()).toString(),created.id());assertNotEquals(A,created.id());assertNotEquals(B,created.id());
        verify(sql).insertModule(2,created.id(),"Basics",1);
    }
    @Test void blankNameCannotWrite() {
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(ResponseStatusException.class,()->service.renameModule(teacher,2,A," ")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(ResponseStatusException.class,()->service.renameModule(teacher,2,A,null)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(ResponseStatusException.class,()->service.renameModule(teacher,2,A,"x".repeat(256))).getStatusCode());
        verifyNoInteractions(sql,mongo,transactions);
    }
    @Test void duplicateMissingAndForeignOrdersCannotWrite() {
        assertThrows(ResponseStatusException.class,()->service.reorderModules(teacher,2,List.of(A,A)));
        assertThrows(ResponseStatusException.class,()->service.reorderModules(teacher,2,List.of(A)));
        assertThrows(ResponseStatusException.class,()->service.reorderItems(teacher,2,A,List.of(I,B)));
        verify(sql,never()).setModuleOrder(anyInt(),anyList());verify(sql,never()).setItemOrder(anyInt(),anyString(),anyList());
    }
    @Test void nullAndMalformedOrdersAreRejectedBeforeAnyOrderWrite() {
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(ResponseStatusException.class,
            ()->service.reorderModules(teacher,2,null)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(ResponseStatusException.class,
            ()->service.reorderItems(teacher,2,"not-a-uuid",List.of(I))).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(ResponseStatusException.class,
            ()->service.reorderItems(teacher,2,null,List.of(I))).getStatusCode());
        verify(sql,never()).setModuleOrder(anyInt(),anyList());
        verify(sql,never()).setItemOrder(anyInt(),anyString(),anyList());
    }
    @Test void validModuleAndMixedItemPermutationsAreSaved() {
        service.reorderModules(teacher,2,List.of(B,A));service.reorderItems(teacher,2,A,List.of(J,I));
        verify(sql).setModuleOrder(2,List.of(B,A));verify(sql).setItemOrder(2,A,List.of(J,I));verifyNoInteractions(mongo);
    }
    @Test void sqlContentBlocksModuleDeletionBeforeMongoOrDelete() {
        when(sql.hasModuleContent(2,A)).thenReturn(true);
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,()->service.deleteModule(teacher,2,A)).getStatusCode());
        verify(sql,never()).deleteEmptyModule(anyInt(),anyString());verifyNoInteractions(mongo);
    }
    @Test void unregisteredMongoAssignmentAlsoBlocksDeletion() {
        when(mongo.hasActiveModuleContent(2,A)).thenReturn(true);
        assertThrows(ResponseStatusException.class,()->service.deleteModule(teacher,2,A));verify(sql,never()).deleteEmptyModule(anyInt(),anyString());
    }
    @Test void emptyModuleCanBeDeletedAndSurvivorsAreRenumbered() {
        service.deleteModule(teacher,2,A);verify(sql).deleteEmptyModule(2,A);verify(sql).setModuleOrder(eq(2),anyList());
    }
    @Test void crossModuleMoveKeepsSnapshotsAndExistingReferenceIdentity() {
        service.moveLesson(teacher,2,L,A,B,0);
        verify(mongo).moveLesson(2,L,3,B,1);verify(sql).moveLesson(2,L,B);
        verify(sql).setItemOrder(2,A,List.of(J));verify(sql).setItemOrder(2,B,List.of(I));
        assertEquals("Unpublished edits",before.get("draft",Document.class).getString("name"));
        assertEquals("Original",before.get("published",Document.class).getString("name"));
        verify(mongo,never()).saveLesson(anyInt(),anyString(),anyLong(),anyMap(),anyBoolean(),anyInt());
    }
    @Test void sameModuleDropUsesBeforeRemovalIndexAndLeavesMongoUntouched() {
        service.moveLesson(teacher,2,L,A,A,2);verify(sql).setItemOrder(2,A,List.of(J,I));verifyNoInteractions(mongo);
    }
    @Test void staleLocationAndInvalidDestinationPositionDoNotWrite() {
        assertThrows(ResponseStatusException.class,()->service.moveLesson(teacher,2,L,B,A,0));
        assertThrows(ResponseStatusException.class,()->service.moveLesson(teacher,2,L,A,B,5));
        verify(mongo,never()).moveLesson(anyInt(),anyString(),anyLong(),anyString(),anyInt());verify(sql,never()).moveLesson(anyInt(),anyString(),anyString());
    }
    @Test void moveRequiresARegisteredLessonAndRecoverableSnapshot() {
        when(sql.findLessonModule(2,L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND,assertThrows(ResponseStatusException.class,
            ()->service.moveLesson(teacher,2,L,A,B,null)).getStatusCode());

        when(sql.findLessonModule(2,L)).thenReturn(Optional.of(A));
        when(mongo.findForChange(2,L)).thenReturn(null);
        assertEquals(HttpStatus.NOT_FOUND,assertThrows(ResponseStatusException.class,
            ()->service.moveLesson(teacher,2,L,A,B,null)).getStatusCode());
        verify(mongo,never()).moveLesson(anyInt(),anyString(),anyLong(),anyString(),anyInt());
        verify(sql,never()).moveLesson(anyInt(),anyString(),anyString());
    }
    @Test void moveRejectsNegativePositionsAndReferencesMissingFromSourceOrder() {
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(ResponseStatusException.class,
            ()->service.moveLesson(teacher,2,L,A,B,-1)).getStatusCode());

        when(sql.findItems(2)).thenReturn(List.of(
            new ModuleItemSummary(I,A,"assessment",null,7,0,"Quiz")));
        assertEquals(HttpStatus.NOT_FOUND,assertThrows(ResponseStatusException.class,
            ()->service.moveLesson(teacher,2,L,A,B,null)).getStatusCode());
        verify(mongo,never()).moveLesson(anyInt(),anyString(),anyLong(),anyString(),anyInt());
        verify(sql,never()).moveLesson(anyInt(),anyString(),anyString());
    }
    @Test void mongoConflictRollsBackWithoutTouchingSqlMembership() {
        doThrow(new ResponseStatusException(HttpStatus.CONFLICT)).when(mongo).moveLesson(2,L,3,B,1);
        assertThrows(ResponseStatusException.class,()->service.moveLesson(teacher,2,L,A,B,null));
        verify(sql,never()).moveLesson(anyInt(),anyString(),anyString());verify(transactions).rollback(any());
        verify(mongo,never()).restoreAfterSqlFailure(anyInt(),anyString(),anyLong(),any());
    }
    @Test void sqlFailureAfterMoveRestoresOnlyOurMongoVersion() {
        doThrow(new IllegalStateException("SQL failure")).when(sql).moveLesson(2,L,B);
        assertThrows(IllegalStateException.class,()->service.moveLesson(teacher,2,L,A,B,null));
        verify(mongo).restoreAfterSqlFailure(2,L,4,before);verify(transactions).rollback(any());
    }
    @Test void sqlFailureIsPreservedWhenMongoCompensationCannotRestore() {
        IllegalStateException failure = new IllegalStateException("SQL failure");
        doThrow(failure).when(sql).moveLesson(2,L,B);
        when(mongo.restoreAfterSqlFailure(2,L,4,before)).thenReturn(false);

        assertSame(failure,assertThrows(IllegalStateException.class,
            ()->service.moveLesson(teacher,2,L,A,B,null)));
        verify(mongo).restoreAfterSqlFailure(2,L,4,before);
    }
    @Test void deletionArchivesBeforeRemovingTheCourseReference() {
        service.deleteLesson(teacher,2,L);
        var calls=inOrder(mongo,sql);calls.verify(mongo).archiveLesson(2,L,3,1);calls.verify(sql).deleteLessonReference(2,L);
    }
    @Test void deletionRejectsStoredSnapshotsWithoutAUsableVersion() {
        when(mongo.findForChange(2,L)).thenReturn(new Document("_id",L));
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,
            ()->service.deleteLesson(teacher,2,L)).getStatusCode());
        when(mongo.findForChange(2,L)).thenReturn(new Document("_id",L).append("version",0));
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,
            ()->service.deleteLesson(teacher,2,L)).getStatusCode());
        verify(mongo,never()).archiveLesson(anyInt(),anyString(),anyLong(),anyInt());
        verify(sql,never()).deleteLessonReference(anyInt(),anyString());
    }
    @Test void failedSqlDeletionRetainsRecoverableContentAndCompensates() {
        doThrow(new IllegalStateException("SQL failure")).when(sql).deleteLessonReference(2,L);
        assertThrows(IllegalStateException.class,()->service.deleteLesson(teacher,2,L));
        verify(mongo).restoreAfterSqlFailure(2,L,4,before);
    }
}
