/** Stores each assessment with its own draft, publication, and private question bank. */
package com.rev.lms_backend.repository;

import static com.mongodb.client.model.Filters.*;

import com.mongodb.client.model.*;

import org.bson.Document;
import org.springframework.stereotype.Repository;

import java.util.*;

@Repository
public class AssessmentContentRepository {
    private final AssessmentMongoStore store;

    public AssessmentContentRepository(AssessmentMongoStore store) {
        this.store = store;
    }

    /** Loads a stored assessment, including an archived one when history must remain readable. */
    public Document find(int id) {
        return store.collection("assessments_mongo").find(eq("assessment_id", id)).first();
    }

    /** Compact draft/published metadata only; question arrays are never needed for module rows. */
    public List<Document> summaries(int courseId) {
        return store.collection("assessments_mongo")
                .find(and(eq("class_id", courseId), eq("deleted_at", null)))
                .projection(
                        Projections.include(
                                "assessment_id",
                                "class_id",
                                "module_id",
                                "version",
                                "published_version",
                                "publication_status",
                                "draft_summary",
                                "published_summary",
                                "deleted_at"))
                .into(new ArrayList<>());
    }

    /** Inserts a new assessment; SQL registration is coordinated by the authoring service. */
    public void insert(Document assessment) {
        store.collection("assessments_mongo").insertOne(assessment);
    }

    /** Version compare-and-set protects another teacher/admin's later edit. */
    public boolean replace(int id, long expectedVersion, Document replacement) {
        return store.collection("assessments_mongo")
                        .replaceOne(
                                and(eq("assessment_id", id), eq("version", expectedVersion)),
                                replacement)
                        .getMatchedCount()
                == 1;
    }

    /** Only rolls back our just-written version; a newer change is never overwritten. */
    public boolean restore(int id, long changedVersion, Document before) {
        return replace(id, changedVersion, before);
    }

    /**
     * Removes only an insert belonging to a rolled-back SQL create; existing records are never
     * matched.
     */
    public void removeUncommitted(String uuid) {
        store.collection("assessments_mongo").deleteOne(and(eq("_id", uuid), eq("version", 1)));
    }
}
