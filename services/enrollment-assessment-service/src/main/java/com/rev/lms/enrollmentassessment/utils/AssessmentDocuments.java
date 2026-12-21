/** Converts stored BSON values into small typed assessment responses. */
package com.rev.lms.enrollmentassessment.utils;

import com.rev.lms.enrollmentassessment.dto.response.*;

import org.bson.Document;

import java.time.Instant;
import java.util.*;

public final class AssessmentDocuments {
    private AssessmentDocuments() {}

    public static int integer(Document d, String field, int fallback) {
        Object value = d.get(field);
        return value instanceof Number n ? n.intValue() : fallback;
    }

    public static long version(Document d) {
        Object value = d.get("version");
        return value instanceof Number n ? n.longValue() : 1;
    }

    public static Instant instant(Document d, String field) {
        Date value = d.getDate(field);
        return value == null ? null : value.toInstant();
    }

    public static List<Document> questions(Document d) {
        return d.getList("question", Document.class, List.of());
    }

    /** Omits correct_option_id in every student-visible question. */
    public static List<AssessmentQuestion> publicQuestions(List<Document> questions) {
        return questions.stream()
                .map(
                        q ->
                                new AssessmentQuestion(
                                        q.getString("id"), q.getString("prompt"), options(q)))
                .toList();
    }

    public static List<AssessmentOption> options(Document q) {
        return q.getList("options", Document.class).stream()
                .map(o -> new AssessmentOption(o.getString("id"), o.getString("label")))
                .toList();
    }

    public static AssessmentBankQuestion bankQuestion(Document q) {
        return new AssessmentBankQuestion(
                q.getString("id"),
                q.getString("prompt"),
                options(q),
                q.getString("correct_option_id"));
    }

    public static Map<String, String> answers(Document d) {
        Document raw = d.get("answers", Document.class);
        Map<String, String> result = new LinkedHashMap<>();
        if (raw != null)
            raw.forEach(
                    (key, value) -> {
                        if (value instanceof String text) result.put(key, text);
                    });
        return result;
    }

    /** Reads an immutable snapshot's key on the server only. */
    public static Map<String, String> answerKey(Document d) {
        Map<String, String> result = new LinkedHashMap<>();
        for (Document q : questions(d))
            result.put(q.getString("id"), q.getString("correct_option_id"));
        return result;
    }
}
