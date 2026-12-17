/** Tests authorization, server author IDs, versions, and SQL transaction failure handling. */
package com.rev.lms_backend.service;
import com.rev.lms_backend.model.Users;
import com.rev.lms_backend.dto.response.ModuleSummary;
import com.rev.lms_backend.repository.LessonMongoRepository;
import com.rev.lms_backend.repository.ModuleSqlRepository;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.server.ResponseStatusException;
import java.security.Principal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class LessonEditorServiceTest {
    static final String LESSON="d0ee025f-a0ab-484b-aa25-cbc28e6249c2";
    static final String MODULE="dc20fddb-b01e-444a-9f83-5e98558463c5";
    CourseAccessService access; ModuleSqlRepository modules; LessonMongoRepository lessons;
    PlatformTransactionManager transactions; LessonEditorService service;
    Principal principal=()->"teacher@example.com";
    @BeforeEach void setup(){
        access=mock(CourseAccessService.class);modules=mock(ModuleSqlRepository.class);lessons=mock(LessonMongoRepository.class);
        transactions=mock(PlatformTransactionManager.class);
        when(transactions.getTransaction(any(TransactionDefinition.class))).thenReturn(new SimpleTransactionStatus());
        service=new LessonEditorService(access,modules,lessons,transactions);
        Users teacher=new Users();teacher.setUserId(1);when(access.requireManager(principal,2)).thenReturn(teacher);
        when(modules.findLessonModuleSummary(2,LESSON)).thenReturn(Optional.of(new ModuleSummary(MODULE,"Basics",0,List.of())));
        when(modules.findModule(2,MODULE)).thenReturn(Optional.of(new ModuleSummary(MODULE,"Basics",0,List.of())));
    }
    private Map<String,Object> content(){return Map.of("name","Java lesson","learningObjectives",List.of("Explain variables"),
        "description",Map.of("type","doc","content",List.of(Map.of("type","paragraph","content",List.of(Map.of("type","text","text","An explanation."))))));}
    private Document doc(String id){return new Document("_id",id).append("version",1).append("draft",new Document(content())).append("published",null);}
    @Test void rejectedManagerNeverReadsOrWritesLessonData(){
        when(access.requireManager(principal,2)).thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN));
        assertThrows(ResponseStatusException.class,()->service.load(principal,2,LESSON));
        assertThrows(ResponseStatusException.class,()->service.create(principal,2,MODULE,content(),false));
        assertThrows(ResponseStatusException.class,()->service.save(principal,2,LESSON,content(),true,1));
        verifyNoInteractions(modules,lessons,transactions);
    }
    @Test void loadRequiresSqlMembershipBeforeMongo(){
        when(modules.findLessonModuleSummary(2,LESSON)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND,assertThrows(ResponseStatusException.class,()->service.load(principal,2,LESSON)).getStatusCode());verifyNoInteractions(lessons);
    }
    @Test void loadReturnsVersionAndBothSnapshots(){
        when(lessons.findEditable(2,LESSON)).thenReturn(doc(LESSON));
        var result=service.load(principal,2,LESSON);assertEquals(1,result.version());assertEquals(MODULE,result.moduleId());assertNull(result.published());assertEquals("Basics",result.moduleName());
    }
    @Test void loadRejectsMissingMongoDocumentAndMalformedIdentifiers(){
        when(lessons.findEditable(2,LESSON)).thenReturn(null);
        assertEquals(HttpStatus.NOT_FOUND,assertThrows(ResponseStatusException.class,
            ()->service.load(principal,2,LESSON)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(ResponseStatusException.class,
            ()->service.load(principal,2,"module-name")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(ResponseStatusException.class,
            ()->service.load(principal,2,null)).getStatusCode());
        verify(lessons,never()).findEditable(2,"module-name");
    }
    @Test void loadCopiesAnExistingPublishedSnapshotIntoTheEditorResponse(){
        Document stored=doc(LESSON).append("published",new Document("name","Released lesson"));
        when(lessons.findEditable(2,LESSON)).thenReturn(stored);

        var result=service.load(principal,2,LESSON);

        assertEquals("Released lesson",result.published().get("name"));
    }
    @Test void createUsesFreshUuidAndAuthenticatedAuthor(){
        when(lessons.insertLesson(eq(2),eq(MODULE),anyString(),anyMap(),eq(false),eq(1))).thenAnswer(call->doc(call.getArgument(2)));
        var result=service.create(principal,2,MODULE,content(),false);
        assertEquals(UUID.fromString(result.id()).toString(),result.id());assertNotEquals(LESSON,result.id());
        verify(modules).lockModule(2,MODULE);verify(modules).insertLesson(2,MODULE,result.id());
        verify(lessons).insertLesson(2,MODULE,result.id(),content(),false,1);
        verify(transactions).commit(any(TransactionStatus.class));verify(transactions,never()).rollback(any());
    }
    @Test void createValidatesModuleIdentityAndMembershipBeforeWriting(){
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(ResponseStatusException.class,
            ()->service.create(principal,2,"not-a-uuid",content(),false)).getStatusCode());
        when(modules.findModule(2,MODULE)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND,assertThrows(ResponseStatusException.class,
            ()->service.create(principal,2,MODULE,content(),false)).getStatusCode());
        verifyNoInteractions(lessons);
    }
    @Test void mongoFailureRollsBackSqlRegistration(){
        when(lessons.insertLesson(eq(2),eq(MODULE),anyString(),anyMap(),eq(true),eq(1)))
            .thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));
        assertThrows(ResponseStatusException.class,()->service.create(principal,2,MODULE,content(),true));
        verify(transactions).rollback(any(TransactionStatus.class));verify(transactions,never()).commit(any());
    }
    @Test void saveUsesLoadedVersionAndAuthenticatedAuthor(){
        when(lessons.saveLesson(2,LESSON,3,content(),true,1)).thenReturn(doc(LESSON).append("version",4));
        assertEquals(4,service.save(principal,2,LESSON,content(),true,3).version());
        verify(lessons).saveLesson(2,LESSON,3,content(),true,1);
    }
    @Test void saveRejectsStoredDocumentsWithoutRequiredSnapshotOrVersion(){
        when(lessons.saveLesson(2,LESSON,1,content(),false,1))
            .thenReturn(new Document("_id",LESSON).append("version",1));
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,
            ()->service.save(principal,2,LESSON,content(),false,1)).getStatusCode());
        when(lessons.saveLesson(2,LESSON,1,content(),false,1))
            .thenReturn(new Document("_id",LESSON).append("draft",new Document(content())));
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,
            ()->service.save(principal,2,LESSON,content(),false,1)).getStatusCode());
    }
    @Test void moduleEditorContextRequiresAnExistingCanonicalModule(){
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(ResponseStatusException.class,
            ()->service.moduleContext(principal,2,"module-name")).getStatusCode());
        when(modules.findModule(2,MODULE)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND,assertThrows(ResponseStatusException.class,
            ()->service.moduleContext(principal,2,MODULE)).getStatusCode());
        when(modules.findModule(2,MODULE))
            .thenReturn(Optional.of(new ModuleSummary(MODULE,"Basics",0,List.of())));
        assertEquals("Basics",service.moduleContext(principal,2,MODULE).moduleName());
    }
    @Test void forgedContentAuditValuesAreRejectedBeforeWrite(){
        Map<String,Object> forged=new HashMap<>(content());forged.put("created_by",999);
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(ResponseStatusException.class,()->service.save(principal,2,LESSON,forged,true,1)).getStatusCode());
        verifyNoInteractions(lessons);
    }
    @Test void invalidVersionCannotWrite(){
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(ResponseStatusException.class,()->service.save(principal,2,LESSON,content(),false,0)).getStatusCode());
        verifyNoInteractions(lessons);
    }
}
