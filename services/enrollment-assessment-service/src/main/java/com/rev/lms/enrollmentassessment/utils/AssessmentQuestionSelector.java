/** Draws assessment-owned bank questions once, then stores the chosen list in the attempt. */
package com.rev.lms.enrollmentassessment.utils;

import org.bson.Document;

import java.util.*;
import java.util.random.RandomGenerator;

public final class AssessmentQuestionSelector {
    private AssessmentQuestionSelector() {}

    /** Fixed questions retain their original order. Only the optional bank draw is shuffled. */
    public static List<Document> select(Document config, RandomGenerator random) {
        List<Document> chosen =
                new ArrayList<>(config.getList("fixed_questions", Document.class, List.of()));
        if (Boolean.TRUE.equals(config.getBoolean("bank_enabled"))) {
            List<Document> pool =
                    new ArrayList<>(config.getList("bank_questions", Document.class, List.of()));
            int count = AssessmentDocuments.integer(config, "bank_draw_count", 0);
            if (count < 1 || count > pool.size())
                throw new IllegalArgumentException("The bank draw must fit its question pool.");
            for (int i = pool.size() - 1; i > 0; i--) {
                int j = random.nextInt(i + 1);
                Collections.swap(pool, i, j);
            }
            chosen.addAll(pool.subList(0, count));
        }
        // Copies prevent later draft edits from mutating a test already started in memory.
        return chosen.stream().map(q -> Document.parse(q.toJson())).toList();
    }

    /**
     * A deterministic manager preview illustrates one possible draw without consuming an attempt.
     */
    public static List<Document> sample(Document config) {
        return select(config, new Random(0));
    }
}
