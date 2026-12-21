package com.rev.lms.enrollmentassessment.repository;
import com.rev.lms.enrollmentassessment.dto.response.ModuleSummary;
import com.rev.lms.enrollmentassessment.service.ContentModuleClient;
import java.security.Principal;
import java.util.Optional;
import org.springframework.stereotype.Component;
/** Module metadata is read over the content-service API, never from its database. */
@Component
public class ModuleSqlRepository {
    private final ContentModuleClient content;
    public ModuleSqlRepository(ContentModuleClient content){this.content=content;}
    public Optional<ModuleSummary> findModule(Principal p,int course,String module){return content.find(p,course,module);}
}
