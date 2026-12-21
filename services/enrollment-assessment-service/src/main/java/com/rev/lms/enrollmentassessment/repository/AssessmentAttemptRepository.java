package com.rev.lms.enrollmentassessment.repository;
import java.time.*;
import java.util.*;
import org.bson.Document;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import static com.rev.lms.enrollmentassessment.repository.SqlDocuments.*;

@Repository
public class AssessmentAttemptRepository {
    private final JdbcTemplate jdbc;
    public AssessmentAttemptRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    private List<Document> list(String where,Object... params){return read(jdbc,"SELECT * FROM assessment_attempts WHERE "+where,params);}
    public Document owned(String id,int assessment,int student){return first(list("_id=? AND assessment_id=? AND student_id=?",id,assessment,student));}
    public Document find(String id){return first(list("_id=?",id));}
    public long count(int assessment,int student){return jdbc.queryForObject("SELECT COUNT(*) FROM assessment_attempts WHERE assessment_id=? AND student_id=?",Long.class,assessment,student);}
    public Document active(int assessment,int student){return first(list("assessment_id=? AND student_id=? AND status='IN_PROGRESS'",assessment,student));}
    public List<Document> forStudent(int course,int student){return list("class_id=? AND student_id=? ORDER BY started_at,_id",course,student);}
    public List<Document> ownedHistory(int assessment,int student){return list("assessment_id=? AND student_id=? ORDER BY started_at,_id",assessment,student);}
    public List<Document> forAssessment(int assessment){return list("assessment_id=? ORDER BY started_at,_id",assessment);}
    public void insert(Document d){SqlDocuments.insert(jdbc,"assessment_attempts",d,"_id,request_id,assessment_id,class_id,module_id,student_id,title,description,status,started_at,deadline_at,submitted_at,snapshot,answers,answer_revision,earned_points,total_points,feedback,grade_synced,created_at,created_by,modified_at,modified_by");}
    @Transactional
    public Document saveAnswers(String id,int student,long revision,Map<String,String> answers,Instant now){
        int n=jdbc.update("UPDATE assessment_attempts SET answers=?,answer_revision=answer_revision+1,modified_at=?,modified_by=? WHERE _id=? AND student_id=? AND status='IN_PROGRESS' AND answer_revision=? AND deadline_at>?",json(answers),utc(now),student,id,student,revision,utc(now));
        return n==1?find(id):null;
    }
    @Transactional
    public Document finish(String id,long revision,Map<String,String> answers,int earned,int total,Instant submitted,Instant now,boolean expired){
        int n=jdbc.update("UPDATE assessment_attempts SET status='SUBMITTED',answers=?,earned_points=?,total_points=?,submitted_at=?,graded_at=?,expired=?,grade_synced=false,answer_revision=answer_revision+1,modified_at=? WHERE _id=? AND status='IN_PROGRESS' AND answer_revision=?",json(answers),earned,total,utc(submitted),utc(now),expired,utc(now),id,revision);
        return n==1?find(id):null;
    }
    public List<Document> expired(Instant now){return list("status='IN_PROGRESS' AND deadline_at<=? ORDER BY deadline_at LIMIT 100",utc(now));}
    public List<Document> unsynced(){return list("status='SUBMITTED' AND grade_synced=false ORDER BY submitted_at LIMIT 100");}
    public void markSynced(Document d){jdbc.update("UPDATE assessment_attempts SET grade_synced=true WHERE _id=? AND modified_at=? AND feedback=?",d.getString("_id"),param(d.get("modified_at")),d.getString("feedback"));}
    public boolean feedback(String id,int assessment,int student,String comment,int author,Instant now){
        return jdbc.update("UPDATE assessment_attempts SET feedback=?,modified_by=?,modified_at=?,grade_synced=false WHERE _id=? AND assessment_id=? AND student_id=? AND status='SUBMITTED'",comment,author,utc(now),id,assessment,student)==1;
    }
    public Document byRequest(int assessment,int student,String request){return first(list("assessment_id=? AND student_id=? AND request_id=?",assessment,student,request));}
    private String json(Map<String,String> answers){Document d=new Document();d.putAll(answers);return d.toJson();}
}
