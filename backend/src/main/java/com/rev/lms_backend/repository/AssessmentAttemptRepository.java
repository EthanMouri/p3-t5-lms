/** Stores one UUID document per assessment attempt, including autosaved answers. */
package com.rev.lms_backend.repository;

import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Updates.*;

import com.mongodb.client.model.*;

import org.bson.Document;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.*;

@Repository
public class AssessmentAttemptRepository {
    private final AssessmentMongoStore store;

    public AssessmentAttemptRepository(AssessmentMongoStore store) {
        this.store = store;
    }

    /** The caller's user ID is part of every student read, not a browser-supplied identity. */
    public Document owned(String id, int assessment, int student) {
        return store.collection("assessment_attempts")
                .find(
                        and(
                                eq("_id", id),
                                eq("assessment_id", assessment),
                                eq("student_id", student)))
                .first();
    }

    /** Manager/scheduler internal read; services establish permission before exposing data. */
    public Document find(String id) {
        return store.collection("assessment_attempts").find(eq("_id", id)).first();
    }

    /**
     * This per-assessment count includes starts, so abandoning a tab cannot reset the allowance.
     */
    public long count(int assessment, int student) {
        return store.collection("assessment_attempts")
                .countDocuments(and(eq("assessment_id", assessment), eq("student_id", student)));
    }

    /** Resumes the same active attempt instead of resetting its clock. */
    public Document active(int assessment, int student) {
        return store.collection("assessment_attempts")
                .find(
                        and(
                                eq("assessment_id", assessment),
                                eq("student_id", student),
                                eq("status", "IN_PROGRESS")))
                .first();
    }

    /** One query obtains this person's course histories for the module list. */
    public List<Document> forStudent(int course, int student) {
        return store.collection("assessment_attempts")
                .find(and(eq("class_id", course), eq("student_id", student)))
                .sort(Sorts.ascending("started_at", "_id"))
                .into(new ArrayList<>());
    }

    /** Student details are filtered in Mongo, not after loading another person's attempts. */
    public List<Document> ownedHistory(int assessment, int student) {
        return store.collection("assessment_attempts")
                .find(and(eq("assessment_id", assessment), eq("student_id", student)))
                .sort(Sorts.ascending("started_at", "_id"))
                .into(new ArrayList<>());
    }

    /** One query supplies assessment rosters; lesson-completion records are never read here. */
    public List<Document> forAssessment(int assessment) {
        return store.collection("assessment_attempts")
                .find(eq("assessment_id", assessment))
                .sort(Sorts.ascending("started_at", "_id"))
                .into(new ArrayList<>());
    }

    /** Start operations are serialized by the SQL enrollment lock in the service. */
    public void insert(Document attempt) {
        store.collection("assessment_attempts").insertOne(attempt);
    }

    /** Saves choices only while the real server deadline is still in the future. */
    public Document saveAnswers(
            String id, int student, long revision, Map<String, String> answers, Instant now) {
        return store.collection("assessment_attempts")
                .findOneAndUpdate(
                        and(
                                eq("_id", id),
                                eq("student_id", student),
                                eq("status", "IN_PROGRESS"),
                                eq("answer_revision", revision),
                                gt("deadline_at", Date.from(now))),
                        combine(
                                set("answers", answerDocument(answers)),
                                inc("answer_revision", 1),
                                set("modified_at", Date.from(now)),
                                set("modified_by", student)),
                        new FindOneAndUpdateOptions().returnDocument(ReturnDocument.AFTER));
    }

    /** A single atomic transition prevents the browser and scheduler from grading twice. */
    public Document finish(
            String id,
            long revision,
            Map<String, String> answers,
            int earned,
            int total,
            Instant submitted,
            Instant now,
            boolean expired) {
        return store.collection("assessment_attempts")
                .findOneAndUpdate(
                        and(
                                eq("_id", id),
                                eq("status", "IN_PROGRESS"),
                                eq("answer_revision", revision)),
                        combine(
                                set("status", "SUBMITTED"),
                                set("answers", answerDocument(answers)),
                                set("earned_points", earned),
                                set("total_points", total),
                                set("submitted_at", Date.from(submitted)),
                                set("graded_at", Date.from(now)),
                                set("expired", expired),
                                set("grade_synced", false),
                                inc("answer_revision", 1),
                                set("modified_at", Date.from(now))),
                        new FindOneAndUpdateOptions().returnDocument(ReturnDocument.AFTER));
    }

    /** Finds deadlines even when students have closed every browser tab. */
    public List<Document> expired(Instant now) {
        return store.collection("assessment_attempts")
                .find(and(eq("status", "IN_PROGRESS"), lte("deadline_at", Date.from(now))))
                .limit(100)
                .into(new ArrayList<>());
    }

    /**
     * Failed SQL cache/notification work is retried without discarding the canonical Mongo score.
     */
    public List<Document> unsynced() {
        return store.collection("assessment_attempts")
                .find(and(eq("status", "SUBMITTED"), ne("grade_synced", true)))
                .limit(100)
                .into(new ArrayList<>());
    }

    public void markSynced(Document synced) {
        store.collection("assessment_attempts")
                .updateOne(
                        and(
                                eq("_id", synced.getString("_id")),
                                eq("modified_at", synced.getDate("modified_at")),
                                eq("feedback", synced.getString("feedback"))),
                        set("grade_synced", true));
    }

    /** Feedback is scoped to this assessment/student/attempt and only submitted work. */
    public boolean feedback(
            String id, int assessment, int student, String comment, int author, Instant now) {
        return store.collection("assessment_attempts")
                        .updateOne(
                                and(
                                        eq("_id", id),
                                        eq("assessment_id", assessment),
                                        eq("student_id", student),
                                        eq("status", "SUBMITTED")),
                                combine(
                                        set("feedback", comment),
                                        set("modified_by", author),
                                        set("modified_at", Date.from(now)),
                                        set("grade_synced", false)))
                        .getMatchedCount()
                == 1;
    }

    /**
     * Replaying the same start request returns its original attempt, even after it was submitted.
     */
    public Document byRequest(int assessment, int student, String request) {
        return store.collection("assessment_attempts")
                .find(
                        and(
                                eq("assessment_id", assessment),
                                eq("student_id", student),
                                eq("request_id", request)))
                .first();
    }

    /** BSON's constructor accepts Object values, while our API map contains only strings. */
    private Document answerDocument(Map<String, String> answers) {
        Document values = new Document();
        values.putAll(answers);
        return values;
    }
}
