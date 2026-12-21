package com.rev.lms.content.repository;

import com.rev.lms.content.dto.response.ModuleItemSummary;
import com.rev.lms.content.dto.response.ModuleSummary;

import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class ModuleMongoRepository {

    private final MongoTemplate mongo;

    public ModuleMongoRepository(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public List<ModuleSummary> findModules(int courseId) {
        Query query = Query.query(
                Criteria.where("class_id").is(courseId)).with(Sort.by("position", "module_id"));

        return mongo.find(query, Document.class, "course_modules")
                .stream()
                .map(this::toModuleSummary)
                .toList();
    }

    public List<ModuleItemSummary> findItems(int courseId) {
        List<ModuleSummary> modules = findModules(courseId);

        if (modules.isEmpty()) {
            return List.of();
        }

        Map<String, Integer> moduleOrder = new HashMap<>();

        for (int index = 0; index < modules.size(); index++) {
            moduleOrder.put(modules.get(index).id(), index);
        }

        Query query = Query.query(
                Criteria.where("class_id").is(courseId)
                        .and("module_id").in(moduleOrder.keySet()));

        return mongo.find(query, Document.class, "module_items")
                .stream()
                .map(this::toModuleItemSummary)
                .sorted(
                        Comparator.comparingInt(
                                (ModuleItemSummary item) -> moduleOrder.get(item.moduleId()))
                                .thenComparingInt(ModuleItemSummary::position)
                                .thenComparing(ModuleItemSummary::id))
                .toList();
    }

    public Optional<ModuleSummary> findModule(
            int courseId, String moduleId) {
        Query query = Query.query(
                Criteria.where("class_id").is(courseId)
                        .and("module_id").is(moduleId));

        Document module = mongo.findOne(
                query, Document.class, "course_modules");

        return Optional.ofNullable(module)
                .map(this::toModuleSummary);
    }

    public Optional<String> findLessonModule(
            int courseId, String lessonId) {
        return findLessonModuleSummary(courseId, lessonId)
                .map(ModuleSummary::id);
    }

    public Optional<ModuleSummary> findLessonModuleSummary(
            int courseId, String lessonId) {
        Query query = Query.query(
                Criteria.where("class_id").is(courseId)
                        .and("lesson_id").is(lessonId)
                        .and("kind").is("LESSON"));

        Document item = mongo.findOne(
                query, Document.class, "module_items");

        if (item == null) {
            return Optional.empty();
        }

        return findModule(courseId, item.getString("module_id"));
    }

    private ModuleSummary toModuleSummary(Document document) {
        return new ModuleSummary(
                document.getString("module_id"),
                document.getString("name"),
                document.get("position", Number.class).intValue(),
                List.of());
    }

    private ModuleItemSummary toModuleItemSummary(Document document) {
        Number assessmentId = document.get("assessment_id", Number.class);

        return new ModuleItemSummary(
                document.getString("item_id"),
                document.getString("module_id"),
                "LESSON".equals(document.getString("kind"))
                        ? "lesson"
                        : "assessment",
                document.getString("lesson_id"),
                assessmentId == null ? null : assessmentId.intValue(),
                document.get("position", Number.class).intValue(),
                null);
    }

    // Transactional organization operations are called by ContentOrganizationService.

    public void insertModule(int courseId, String moduleId, String name, int authorId) {
        int position = findModules(courseId).stream().mapToInt(ModuleSummary::position)
                .max().orElse(-1) + 1;
        mongo.insert(new Document("_id", moduleId)
                .append("module_id", moduleId).append("class_id", courseId)
                .append("name", name).append("position", position)
                .append("created_by", authorId).append("created_at", new java.util.Date()),
                "course_modules");
    }

    public void renameModule(int courseId, String moduleId, String name) {
        Query query = Query.query(Criteria.where("class_id").is(courseId)
                .and("module_id").is(moduleId));
        requireMatched(mongo.updateFirst(query, new Update().set("name", name),
                Document.class, "course_modules").getMatchedCount());
    }

    public boolean hasModuleContent(int courseId, String moduleId) {
        Query query = Query.query(Criteria.where("class_id").is(courseId)
                .and("module_id").is(moduleId));
        return mongo.exists(query, Document.class, "module_items");
    }

    public void deleteEmptyModule(int courseId, String moduleId) {
        Query query = Query.query(Criteria.where("class_id").is(courseId)
                .and("module_id").is(moduleId));
        requireMatched(mongo.remove(query, Document.class, "course_modules").getDeletedCount());
    }

    public void setModuleOrder(int courseId, List<String> ids) {
        for (int index = 0; index < ids.size(); index++) {
            Query query = Query.query(Criteria.where("class_id").is(courseId)
                    .and("module_id").is(ids.get(index)));
            requireMatched(mongo.updateFirst(query, new Update().set("position", index),
                    Document.class, "course_modules").getMatchedCount());
        }
    }

    public void insertLesson(int courseId, String moduleId, String lessonId) {
        Query query = Query.query(Criteria.where("class_id").is(courseId)
                .and("module_id").is(moduleId)).with(Sort.by(Sort.Direction.DESC, "position")).limit(1);
        Document lastItem = mongo.findOne(query, Document.class, "module_items");
        int position = lastItem == null ? 0 : lastItem.get("position", Number.class).intValue() + 1;
        String itemId = java.util.UUID.randomUUID().toString();
        mongo.insert(new Document("_id", itemId)
                .append("item_id", itemId).append("class_id", courseId)
                .append("module_id", moduleId).append("kind", "LESSON")
                .append("lesson_id", lessonId).append("assessment_id", null)
                .append("position", position), "module_items");
    }

    public void setItemOrder(int courseId, String moduleId, List<String> ids) {
        for (int index = 0; index < ids.size(); index++) {
            Query query = Query.query(Criteria.where("class_id").is(courseId)
                    .and("module_id").is(moduleId).and("item_id").is(ids.get(index)));
            requireMatched(mongo.updateFirst(query, new Update().set("position", index),
                    Document.class, "module_items").getMatchedCount());
        }
    }

    public void moveLesson(int courseId, String lessonId, String targetModuleId) {
        requireMatched(mongo.updateFirst(lessonReference(courseId, lessonId),
                new Update().set("module_id", targetModuleId),
                Document.class, "module_items").getMatchedCount());
    }

    public void deleteLessonReference(int courseId, String lessonId) {
        requireMatched(mongo.remove(lessonReference(courseId, lessonId),
                Document.class, "module_items").getDeletedCount());
    }

    public record ReferenceStatus(long version,boolean linked,String moduleId) {}
    public ReferenceStatus assessmentReference(int course,int assessment) {
        Document marker=mongo.findOne(Query.query(Criteria.where("_id").is(assessment).and("course_id").is(course)),Document.class,"assessment_reference_versions");
        Document item=mongo.findOne(Query.query(Criteria.where("class_id").is(course).and("assessment_id").is(assessment).and("kind").is("ASSESSMENT")),Document.class,"module_items");
        return new ReferenceStatus(marker==null?-1:marker.get("version",Number.class).longValue(),item!=null,item==null?null:item.getString("module_id"));
    }

    /** Idempotent reference projection; assessment identity remains owned by enrollment. */
    public void applyAssessmentReference(int course, int assessment, String module, boolean linked, Integer targetIndex, long version) {
        Query marker=Query.query(Criteria.where("_id").is(assessment));
        Document last=mongo.findOne(marker,Document.class,"assessment_reference_versions");
        if(last!=null) {
            long previous=last.get("version",Number.class).longValue();
            if(version<0?previous>=0:previous>=version)return;
        }
        Query ref=Query.query(Criteria.where("class_id").is(course).and("assessment_id").is(assessment).and("kind").is("ASSESSMENT"));
        Document old=mongo.findOne(ref,Document.class,"module_items");
        String oldModule=old==null?null:old.getString("module_id");
        if (!linked) {
            mongo.remove(ref,Document.class,"module_items");
        } else {
            if(findModule(course,module).isEmpty()) throw new IllegalStateException("Assessment destination module no longer exists.");
            String item=old==null?java.util.UUID.randomUUID().toString():old.getString("item_id");
            var target=new java.util.ArrayList<>(findItems(course).stream().filter(x->module.equals(x.moduleId())&&!java.util.Objects.equals(x.assessmentId(),assessment)).map(ModuleItemSummary::id).toList());
            int requested=targetIndex==null?target.size():targetIndex;
            if(old!=null&&module.equals(oldModule)&&targetIndex!=null&&old.getInteger("position")<requested)requested--;
            int position=Math.max(0,Math.min(target.size(),requested));
            if(old==null) mongo.insert(new Document("_id",item).append("item_id",item).append("class_id",course).append("module_id",module).append("kind","ASSESSMENT").append("assessment_id",assessment).append("lesson_id",null).append("position",position),"module_items");
            else mongo.updateFirst(ref,new Update().set("module_id",module).set("position",position),Document.class,"module_items");
            target.add(position,item);
            setItemOrder(course,module,target);
        }
        if(oldModule!=null&&(!linked||!oldModule.equals(module))) setItemOrder(course,oldModule,findItems(course).stream().filter(x->oldModule.equals(x.moduleId())).map(ModuleItemSummary::id).toList());
        mongo.upsert(marker,new Update().set("version",version).set("course_id",course),Document.class,"assessment_reference_versions");
    }

    private Query lessonReference(int courseId, String lessonId) {
        return Query.query(Criteria.where("class_id").is(courseId)
                .and("lesson_id").is(lessonId).and("kind").is("LESSON"));
    }

    private void requireMatched(long count) {
        if (count != 1) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT,
                    "The content list changed. Reload before continuing.");
        }
    }
}
