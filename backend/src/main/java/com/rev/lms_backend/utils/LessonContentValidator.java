/** Validates editable lesson JSON before a database write. */
package com.rev.lms_backend.utils;

import java.net.URI;
import java.util.*;

/** Keeps client audit/identity fields out of content and rejects unsafe rich-text URLs. */
public final class LessonContentValidator {
    private static final Set<String> FIELDS = Set.of("name", "learningObjectives", "description", "videoUrl",
        "realWorldExample", "implementation", "practiceActivity", "practiceSolution", "practiceQuestions");
    private static final Set<String> NODES = Set.of("doc", "paragraph", "heading", "text", "bulletList", "orderedList",
        "listItem", "blockquote", "horizontalRule", "hardBreak", "codeBlock", "image", "table", "tableRow", "tableCell", "tableHeader");
    private static final Set<String> MARKS = Set.of("bold", "italic", "underline", "strike", "code", "link");
    private static final Set<String> ATTRS = Set.of("level", "start", "language", "src", "alt", "title", "width", "height",
        "colspan", "rowspan", "colwidth", "textAlign", "href", "target", "rel", "class");

    /** Utility class; callers use validate directly. */
    private LessonContentValidator() {}

    /** Returns cleaned content; invalid input throws a readable IllegalArgumentException. */
    public static Map<String, Object> validate(Map<String, Object> content) {
        if (content == null) fail("Lesson content is required.");
        if (!FIELDS.containsAll(content.keySet())) fail("Lesson content contains unsupported fields.");
        Map<String, Object> result = new LinkedHashMap<>(content);
        String name = text(content.get("name"), "Enter a lesson name.").trim();
        if (name.length() > 255) fail("Lesson names must be at most 255 characters.");
        result.put("name", name);
        List<?> objectives = list(content.get("learningObjectives"), "Learning objectives are required.");
        if (objectives.isEmpty()) fail("Enter at least one learning objective.");
        result.put("learningObjectives", objectives.stream().map(value -> text(value, "Fill every learning objective.").trim()).toList());
        if (!richDocument(content.get("description"))) fail("Add a topic explanation.");
        for (String section : List.of("realWorldExample", "implementation", "practiceActivity", "practiceSolution")) {
            Object value = content.get(section);
            if (value == null || !richDocument(value)) result.remove(section);
        }
        if (result.containsKey("practiceSolution") && !result.containsKey("practiceActivity")) {
            fail("Add a practice activity before its solution.");
        }
        Object video = content.get("videoUrl");
        if (video == null || video instanceof String s && s.isBlank()) result.remove("videoUrl");
        else {
            String url = text(video, "Enter a YouTube URL.").trim();
            URI uri = webUri(url, true);
            if (!Set.of("youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be", "www.youtube-nocookie.com", "youtube-nocookie.com")
                .contains(uri.getHost().toLowerCase(Locale.ROOT))) fail("Enter a valid HTTPS YouTube URL.");
            result.put("videoUrl", url);
        }
        Object questions = content.get("practiceQuestions");
        if (questions == null) result.remove("practiceQuestions");
        else {
            List<?> values = list(questions, "Practice questions must be a list.");
            if (values.isEmpty()) result.remove("practiceQuestions");
            else validateQuestions(values);
        }
        return result;
    }

    /** Validates distinct UUIDs independently of repeated question or answer text. */
    private static void validateQuestions(List<?> questions) {
        Set<String> ids = new HashSet<>();
        for (Object value : questions) {
            Map<?, ?> question = map(value, "Invalid practice question.");
            uniqueId(question.get("id"), ids);
            text(question.get("prompt"), "Enter every practice question.");
            List<?> options = list(question.get("options"), "Answer choices are required.");
            if (options.size() < 2) fail("Each practice question needs at least two choices.");
            Set<String> choices = new HashSet<>();
            for (Object choice : options) {
                Map<?, ?> option = map(choice, "Invalid answer choice.");
                String id = uniqueId(option.get("id"), ids);
                choices.add(id);
                text(option.get("text"), "Fill every answer choice.");
            }
            if (!choices.contains(question.get("correctOptionId"))) fail("Select a valid correct answer.");
        }
    }

    /** Accepts a canonical UUID and disallows reuse anywhere in these questions/choices. */
    private static String uniqueId(Object value, Set<String> ids) {
        String id = text(value, "Question and choice IDs must be UUIDs.");
        try {
            if (!UUID.fromString(id).toString().equalsIgnoreCase(id)) fail("Question and choice IDs must be UUIDs.");
        } catch (IllegalArgumentException error) { fail("Question and choice IDs must be UUIDs."); }
        if (!ids.add(id.toLowerCase(Locale.ROOT))) fail("Question and choice IDs must be unique.");
        return id;
    }

    /** Requires the editor's JSON document shape and determines whether it has usable content. */
    private static boolean richDocument(Object value) {
        Map<?, ?> root = map(value, "Lesson sections must contain rich-text documents.");
        if (!"doc".equals(root.get("type"))) fail("Lesson sections must start with a document node.");
        return node(root, 0);
    }

    /** Checks allowed nodes, marks, attributes, URLs, and bounded nesting. */
    private static boolean node(Map<?, ?> value, int depth) {
        if (depth > 64) fail("Lesson formatting is nested too deeply.");
        String type = text(value.get("type"), "Every content node needs a type.");
        if (!NODES.contains(type)) fail("Unsupported lesson formatting: " + type);
        checkAttrs(value.get("attrs"));
        boolean meaningful = false;
        if ("text".equals(type)) meaningful = !textAllowBlank(value.get("text")).isBlank();
        if ("image".equals(type)) {
            Map<?, ?> attrs = map(value.get("attrs"), "Images need a URL.");
            webUri(text(attrs.get("src"), "Images need a URL."), true); meaningful = true;
        }
        if (value.get("marks") != null) for (Object raw : list(value.get("marks"), "Invalid text marks.")) {
            Map<?, ?> mark = map(raw, "Invalid text mark.");
            String markType = text(mark.get("type"), "A text mark needs a type.");
            if (!MARKS.contains(markType)) fail("Unsupported text formatting.");
            checkAttrs(mark.get("attrs"));
            if ("link".equals(markType)) {
                Map<?, ?> attrs = map(mark.get("attrs"), "Links need a URL.");
                webUri(text(attrs.get("href"), "Links need a URL."), false);
            }
        }
        if (value.get("content") != null) for (Object raw : list(value.get("content"), "Invalid section content.")) {
            meaningful = node(map(raw, "Invalid content node."), depth + 1) || meaningful;
        }
        return meaningful;
    }

    /** Rejects event handlers and raw style attributes instead of trusting pasted JSON. */
    private static void checkAttrs(Object value) {
        if (value == null) return;
        Map<?, ?> attrs = map(value, "Invalid formatting attributes.");
        if (!ATTRS.containsAll(attrs.keySet())) fail("Unsupported formatting attributes.");
    }

    /** Accepts only ordinary web URLs without embedded credentials. */
    private static URI webUri(String value, boolean httpsOnly) {
        try {
            URI uri = URI.create(value);
            String scheme = uri.getScheme();
            if (uri.getHost() == null || uri.getUserInfo() != null || scheme == null ||
                !("https".equalsIgnoreCase(scheme) || !httpsOnly && "http".equalsIgnoreCase(scheme))) {
                fail("Use a valid " + (httpsOnly ? "HTTPS" : "HTTP or HTTPS") + " URL.");
            }
            return uri;
        } catch (IllegalArgumentException error) { throw new IllegalArgumentException("Enter a valid web URL."); }
    }
    /** Reads a required nonblank string. */
    private static String text(Object value, String message) {
        if (!(value instanceof String text) || text.isBlank()) throw new IllegalArgumentException(message);
        return text;
    }
    /** Allows whitespace in code/text nodes while requiring a string value. */
    private static String textAllowBlank(Object value) {
        if (!(value instanceof String text)) throw new IllegalArgumentException("Invalid text node.");
        return text;
    }
    /** Reads a JSON object with a readable failure. */
    private static Map<?, ?> map(Object value, String message) {
        if (!(value instanceof Map<?, ?> result)) throw new IllegalArgumentException(message);
        return result;
    }
    /** Reads a JSON array with a readable failure. */
    private static List<?> list(Object value, String message) {
        if (!(value instanceof List<?> result)) throw new IllegalArgumentException(message);
        return result;
    }
    /** Stops validation without changing any database content. */
    private static void fail(String message) { throw new IllegalArgumentException(message); }
}
