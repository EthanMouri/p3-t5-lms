package com.rev.lms.content.events;

import com.mongodb.*;
import com.mongodb.client.*;
import com.rev.lms.content.configuration.MongoTransactionConfiguration;
import com.rev.lms.content.repository.*;
import com.rev.lms.content.dto.response.ModuleItemSummary;
import org.bson.Document;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.mongodb.core.*;
import org.springframework.data.mongodb.core.query.*;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="RUN_CONTENT_DATABASE_TESTS",matches="true")
class AssessmentReferenceProjectionTest {
    static MongoClient client;
    static MongoTemplate mongo;
    static ModuleMongoRepository modules;
    static AssessmentReferenceListener listener;
    int course, assessment;
    String first, second;
    boolean cleanup;
    @BeforeAll static void connect() {
        var password=Objects.requireNonNull(System.getenv("MONGODB_CONTENT_SERVICE_PASSWORD"));
        var builder=MongoClientSettings.builder().applyToClusterSettings(c->c.hosts(List.of(new ServerAddress("127.0.0.1",27019))))
                .credential(MongoCredential.createCredential("content_service","content_db",password.toCharArray()));
        var config=new MongoTransactionConfiguration();
        config.contentReplicaSetConnection().customize(builder);
        client=MongoClients.create(builder.build());
        var factory=new SimpleMongoClientDatabaseFactory(client,"content_db");
        mongo=new MongoTemplate(factory);
        modules=new ModuleMongoRepository(mongo);
        listener=new AssessmentReferenceListener(modules,new ProcessedCourseEventRepository(mongo),
                config.mongoTransactionManager(factory),new CourseReferenceRepository(mongo));
    }
    @BeforeEach void fixture() {
        course=ThreadLocalRandom.current().nextInt(1_000_000_000,2_000_000_000);
        assessment=ThreadLocalRandom.current().nextInt(1_000_000_000,2_000_000_000);
        assertTrue(modules.findModules(course).isEmpty());
        assertTrue(modules.findItems(course).isEmpty());
        assertFalse(mongo.exists(Query.query(Criteria.where("assessment_id").is(assessment)),Document.class,"module_items"));
        assertFalse(mongo.exists(Query.query(Criteria.where("_id").is(assessment)),Document.class,"assessment_reference_versions"));
        assertFalse(mongo.exists(Query.query(Criteria.where("class_id").is(course)),Document.class,"course_references"));
        cleanup=true;
        first=UUID.randomUUID().toString();second=UUID.randomUUID().toString();
        modules.insertModule(course,first,"First",12);
        modules.insertModule(course,second,"Second",12);
        modules.insertLesson(course,first,UUID.randomUUID().toString());
        modules.insertLesson(course,first,UUID.randomUUID().toString());
    }
    @AfterEach void remove() {
        if(!cleanup)return;
        for(var c:List.of("course_modules","module_items","course_references"))
            mongo.remove(Query.query(Criteria.where("class_id").is(course)),Document.class,c);
        for(var c:List.of("processed_events","assessment_reference_versions"))
            mongo.remove(Query.query(Criteria.where("course_id").is(course)),Document.class,c);
    }
    @AfterAll static void close(){if(client!=null)client.close();}
    Document message(String type,String module,Integer index,Long version){
        var p=new Document("courseId",course).append("assessmentId",assessment).append("moduleId",module);
        if(index!=null)p.append("targetIndex",index);
        if(version!=null)p.append("referenceVersion",version);
        return new Document("eventId",UUID.randomUUID().toString()).append("eventType",type).append("schemaVersion",1).append("payload",p);
    }
    void receive(Document event){listener.receive(Integer.toString(course),event.toJson());}
    List<ModuleItemSummary> in(String module){return modules.findItems(course).stream().filter(i->module.equals(i.moduleId())).toList();}
    ModuleItemSummary linked(){return modules.findItems(course).stream().filter(i->Objects.equals(i.assessmentId(),assessment)).findFirst().orElseThrow();}
    @Test void projectionMovesOneReferenceAndRejectsStaleOrDuplicateEvents(){
        assertEquals(new ModuleMongoRepository.ReferenceStatus(-1,false,null),modules.assessmentReference(course,assessment));
        receive(message("AssessmentGraded",first,null,null));
        assertFalse(modules.assessmentReference(course,assessment).linked());
        var initial=message("AssessmentLinked",first,null,null);
        receive(initial);receive(initial);
        var identity=linked().id();
        assertEquals(2,linked().position());
        assertEquals(-1,modules.assessmentReference(course,assessment).version());
        receive(message("AssessmentLinked",first,0,null));
        assertEquals(0,linked().position());
        receive(message("AssessmentLinked",first,3,1L));
        assertEquals(2,linked().position());
        receive(message("AssessmentLinked",first,0,2L));
        assertEquals(0,linked().position());
        receive(message("AssessmentLinked",first,null,3L));
        assertEquals(2,linked().position());
        receive(message("AssessmentLinked",second,100,4L));
        assertEquals(second,linked().moduleId());assertEquals(identity,linked().id());
        assertEquals(List.of(0,1),in(first).stream().map(ModuleItemSummary::position).toList());
        receive(message("AssessmentLinked",first,0,3L));
        receive(message("AssessmentLinked",first,0,null));
        receive(message("AssessmentUnlinked",second,null,4L));
        assertEquals(second,linked().moduleId());
        var invalid=message("AssessmentLinked",UUID.randomUUID().toString(),null,5L);
        assertThrows(IllegalStateException.class,()->receive(invalid));
        assertEquals(4,modules.assessmentReference(course,assessment).version());
        assertFalse(new ProcessedCourseEventRepository(mongo).alreadyProcessed(invalid.getString("eventId")));
        receive(message("AssessmentUnlinked",second,null,5L));
        assertEquals(new ModuleMongoRepository.ReferenceStatus(5,false,null),modules.assessmentReference(course,assessment));
        receive(message("AssessmentUnlinked",second,null,6L));
        assertEquals(6,modules.assessmentReference(course,assessment).version());
    }
    @Test void invalidEventMetadataDoesNotCreateReferences(){
        var base=message("AssessmentLinked",first,0,1L);
        assertThrows(IllegalArgumentException.class,()->listener.receive("wrong",base.toJson()));
        assertThrows(IllegalArgumentException.class,()->receive(new Document(base).append("schemaVersion",2)));
        for(String k:List.of("courseId","assessmentId")){
            var event=new Document(base).append("payload",new Document(base.get("payload",Document.class)).append(k,0));
            assertThrows(IllegalArgumentException.class,()->receive(event));
        }
        assertThrows(IllegalArgumentException.class,()->receive(message("AssessmentLinked","invalid",0,1L)));
        assertFalse(modules.assessmentReference(course,assessment).linked());
    }
}
