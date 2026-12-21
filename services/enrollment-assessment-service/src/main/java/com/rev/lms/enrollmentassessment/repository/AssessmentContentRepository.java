package com.rev.lms.enrollmentassessment.repository;
import java.util.*;
import org.bson.Document;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import static com.rev.lms.enrollmentassessment.repository.SqlDocuments.*;

@Repository
public class AssessmentContentRepository {
    private static final String COLS="assessment_id,class_id,module_id,created_at,created_by,deleted_at,version,modified_at,modified_by,draft,published,draft_summary,published_summary,published_version,publication_status";
    private final JdbcTemplate jdbc;
    public AssessmentContentRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public Document find(int id){return first(read(jdbc,"SELECT * FROM assessment_content WHERE assessment_id=?",id));}
    public List<Document> summaries(int course){return read(jdbc,"SELECT assessment_id,class_id,module_id,version,published_version,publication_status,draft_summary,published_summary,deleted_at FROM assessment_content WHERE class_id=? AND deleted_at IS NULL ORDER BY assessment_id",course);}
    public void insert(Document d){SqlDocuments.insert(jdbc,"assessment_content",d,"_id,"+COLS);}
    public boolean replace(int id,long version,Document d){return SqlDocuments.replace(jdbc,"assessment_content",d,COLS,"assessment_id=? AND version=?",id,version)==1;}
    public boolean restore(int id,long version,Document d){return replace(id,version,d);}
    public void removeUncommitted(String id){jdbc.update("DELETE FROM assessment_content WHERE _id=? AND version=1",id);}
}
