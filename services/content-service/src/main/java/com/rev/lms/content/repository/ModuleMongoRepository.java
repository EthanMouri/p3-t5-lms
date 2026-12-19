package com.rev.lms.content.repository;

import com.rev.lms.content.dto.response.ModuleItemSummary;
import com.rev.lms.content.dto.response.ModuleSummary;

import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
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
}