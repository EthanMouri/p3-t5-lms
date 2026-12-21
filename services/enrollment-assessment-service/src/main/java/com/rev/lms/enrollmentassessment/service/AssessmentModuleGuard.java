package com.rev.lms.enrollmentassessment.service;

import java.security.Principal;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AssessmentModuleGuard {
    private final JdbcTemplate jdbc;
    private final CourseAccessService access;
    public AssessmentModuleGuard(JdbcTemplate jdbc,CourseAccessService access){this.jdbc=jdbc;this.access=access;}

    private boolean locked(int course,String module) {
        try { if(!UUID.fromString(module).toString().equalsIgnoreCase(module))throw new IllegalArgumentException(); }
        catch(RuntimeException failure){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid module ID.");}
        jdbc.update("INSERT IGNORE INTO assessment_module_guard(class_id,module_id) VALUES(?,?)",course,module);
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT deleting FROM assessment_module_guard WHERE class_id=? AND module_id=? FOR UPDATE",Boolean.class,course,module));
    }

    /** Caller must be in the assessment insert/move transaction. */
    public void requireAvailable(int course,String module) {
        if(locked(course,module))throw new ResponseStatusException(HttpStatus.CONFLICT,"Module is being deleted.");
    }

    /** Idempotent two-phase delete reservation. No assessment can link after a successful reservation. */
    @Transactional
    public void reserve(Principal p,int course,String module) {
        access.requireEditor(p,course);
        locked(course,module);
        long count=jdbc.queryForObject("SELECT COUNT(*) FROM assessments WHERE class_id=? AND module_id=? AND deleted_at IS NULL",Long.class,course,module);
        if(count>0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Remove all assessments first.");
        jdbc.update("UPDATE assessment_module_guard SET deleting=TRUE WHERE class_id=? AND module_id=?",course,module);
    }

    @Transactional
    public void release(Principal p,int course,String module) {
        access.requireEditor(p,course);
        locked(course,module);
        jdbc.update("UPDATE assessment_module_guard SET deleting=FALSE WHERE class_id=? AND module_id=?",course,module);
    }
}
