package com.rev.lms.enrollmentassessment.service;
import com.rev.lms.enrollmentassessment.dto.response.ModuleSummary;
import java.security.Principal;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
@Component
public class ContentModuleClient {
    private final AuthenticatedServiceClient content;
    private final CourseAccessService access;
    public ContentModuleClient(CourseAccessService access,@Value("${lms.enrollment.content-url:http://127.0.0.1:8083}") String url){this.access=access;content=new AuthenticatedServiceClient(url,"Content Service");}
    public Optional<ModuleSummary> find(Principal p,int course,String module){
        var data=content.get("/api/v1/courses/{course}/modules/{module}/editor",access.requireCurrent(p).token(),course,module);
        return Optional.of(new ModuleSummary(module,content.text(data,"moduleName"),0,List.of()));
    }
}
