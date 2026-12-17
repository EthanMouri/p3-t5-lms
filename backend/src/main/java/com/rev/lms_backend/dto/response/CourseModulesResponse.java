/** Ordered course content and progress belonging only to the authenticated viewer. */
package com.rev.lms_backend.dto.response;
import java.util.*;
import java.time.Instant;
public record CourseModulesResponse(int courseId,String courseTitle,List<ModuleSummary> modules,boolean canManage,
    List<String> completedLessonIds,Map<Integer,AssessmentSummary> assessments,Instant serverNow) {
    /** Keeps the existing module reader usable without coupling it to assessment/progress services. */
    public CourseModulesResponse(int id,String title,List<ModuleSummary> modules,boolean manage){this(id,title,modules,manage,List.of(),Map.of(),null);}
}
