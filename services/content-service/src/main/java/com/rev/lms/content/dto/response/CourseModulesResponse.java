/** Ordered course content and progress belonging only to the authenticated viewer. */
package com.rev.lms.content.dto.response;
import java.util.*;
import java.time.Instant;
public record CourseModulesResponse(int courseId,String courseTitle,List<ModuleSummary> modules,boolean canManage,
    List<String> completedLessonIds,Map<Integer,AssessmentSummary> assessments,Instant serverNow, boolean assessmentsAvailable) {
    public CourseModulesResponse(int id,String title,List<ModuleSummary> modules,boolean manage,List<String> completed,Map<Integer,AssessmentSummary> assessments,Instant now) {
        this(id,title,modules,manage,completed,assessments,now,true);
    }
    /** Keeps the existing module reader usable without coupling it to assessment/progress services. */
    public CourseModulesResponse(int id,String title,List<ModuleSummary> modules,boolean manage){this(id,title,modules,manage,List.of(),Map.of(),null);}
}
