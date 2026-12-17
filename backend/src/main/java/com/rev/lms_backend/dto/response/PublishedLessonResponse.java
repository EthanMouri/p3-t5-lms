/** Published lesson body and private completion, never another student's activity. */
package com.rev.lms_backend.dto.response;
import java.util.Map;
public record PublishedLessonResponse(String id,String moduleId,int courseId,Map<String,Object> content,boolean completed,boolean canManage){
    public PublishedLessonResponse(String id,String module,int course,Map<String,Object> content){this(id,module,course,content,false,false);}
}
