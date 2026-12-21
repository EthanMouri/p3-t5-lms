package com.rev.lms.content.events;

import com.rev.lms.content.repository.ModuleMongoRepository;
import com.rev.lms.content.repository.ProcessedCourseEventRepository;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.bson.Document;
import java.util.UUID;

/** Apply the enrollment service's module reference events in the content-owned database. */
@Component
public class AssessmentReferenceListener {
    private final ModuleMongoRepository modules;
    private final ProcessedCourseEventRepository processed;
    private final TransactionTemplate transactions;
    private final com.rev.lms.content.repository.CourseReferenceRepository courses;
    public AssessmentReferenceListener(ModuleMongoRepository modules,ProcessedCourseEventRepository processed,MongoTransactionManager manager,com.rev.lms.content.repository.CourseReferenceRepository courses){
        this.modules=modules;this.processed=processed;this.courses=courses;transactions=new TransactionTemplate(manager);
    }
    @KafkaListener(topics="${lms.content.kafka.assessment-topic:lms.assessment.events}",containerFactory="contentCourseEventsKafkaListenerContainerFactory")
    public void receive(@Header(KafkaHeaders.RECEIVED_KEY) String key,String message){
        Document event=Document.parse(message);
        String type=event.getString("eventType");
        if(!"AssessmentLinked".equals(type)&&!"AssessmentUnlinked".equals(type))return;
        String id=UUID.fromString(event.getString("eventId")).toString();
        Document payload=event.get("payload",Document.class);
        int course=payload.getInteger("courseId"),assessment=payload.getInteger("assessmentId");
        String module=payload.getString("moduleId");
        if(course<=0||assessment<=0||!Integer.toString(course).equals(key)||event.getInteger("schemaVersion")!=1)throw new IllegalArgumentException("Invalid assessment reference event.");
        UUID.fromString(module);
        transactions.executeWithoutResult(status->{
            if(processed.alreadyProcessed(id))return;
            courses.lockCourse(course,"PUBLISHED");
            Number version=payload.get("referenceVersion",Number.class);
            modules.applyAssessmentReference(course,assessment,module,"AssessmentLinked".equals(type),payload.getInteger("targetIndex"),version==null?-1:version.longValue());
            processed.record(id,course);
        });
    }
}
