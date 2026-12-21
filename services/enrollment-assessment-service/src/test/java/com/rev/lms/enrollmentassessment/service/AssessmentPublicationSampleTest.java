package com.rev.lms.enrollmentassessment.service;
import com.rev.lms.enrollmentassessment.dto.request.*;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import com.rev.lms.enrollmentassessment.utils.AssessmentDocuments;
import com.rev.lms.enrollmentassessment.utils.AssessmentRules;
class AssessmentPublicationSampleTest {
    final Clock clock=Clock.fixed(Instant.parse("2026-12-20T12:00:00Z"),ZoneOffset.UTC);
    final AssessmentPublicationService service=new AssessmentPublicationService(clock);
    AssessmentSaveRequest config(AssessmentQuestionInput question,boolean publish,boolean bank){
        return new AssessmentSaveRequest("Sample","Description",clock.instant(),clock.instant().plusSeconds(60),null,3,List.of(question),bank,0,List.of(),publish,1L);
    }
    @Test void sampleQuestionsRemainLabeledAfterEditingAndPublishing(){
        var q=new AssessmentQuestionInput("ai-temp","Example",List.of(new AssessmentOptionInput("a","A"),new AssessmentOptionInput("b","B")),"a");
        var draft=service.configure(config(q,false,true),null,11);
        var old=service.fixed(draft).getFirst();
        assertEquals("AI_DRAFT",old.getString("source"));assertEquals("DRAFT",old.getString("status"));
        var input=new AssessmentQuestionInput(old.getString("id"),old.getString("prompt"),old.getList("options",Document.class).stream().map(o->new AssessmentOptionInput(o.getString("id"),o.getString("label"))).toList(),old.getString("correct_option_id"));
        var approved=service.fixed(service.configure(config(input,true,false),draft,11)).getFirst();
        assertEquals("AI_DRAFT",approved.getString("source"));assertEquals("APPROVED",approved.getString("status"));
    }
    @Test void answerDecodingAndOptionalFieldsHandleLegacyValues(){
        assertEquals(Map.of(),AssessmentDocuments.answers(new Document()));
        assertEquals(Map.of("a","b"),AssessmentDocuments.answers(new Document("answers",new Document("a","b").append("notString",1))));
        assertEquals(1,AssessmentDocuments.version(new Document()));assertEquals(7,AssessmentDocuments.integer(new Document(),"missing",7));
        assertEquals("red",AssessmentRules.scoreBand(0,0));
    }
}
