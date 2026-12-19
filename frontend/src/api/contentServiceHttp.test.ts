// @vitest-environment node
/// <reference types="node" />
// This test is enabled only by ContentFrontendIntegrationTest, which generates temporary credentials,
// starts the actual Content Service on an available port, and removes its test data afterward.
import { env } from "node:process";
import { afterAll, describe, expect, it } from "vitest";
import api from "./axios";
import { createModule, deleteModule, renameModule, reorderModules, reorderItems, moveLesson, deleteLesson } from "./courseManagementApi";
import { getPublishedCourseModules, getPublishedLesson } from "./lessonContentApi";
import { createDatabaseLesson, getLessonEditor, getModuleEditorContext, saveDatabaseLesson } from "./lessonEditorApi";
import { completeLesson } from "../features/assessments/assessmentApi";
import type { Lesson } from "../interfaces/Lessons/Lesson";

const testBaseUrl = env.CONTENT_TEST_BASE_URL;
const courseId = Number(env.CONTENT_TEST_COURSE_ID);
const originalBaseUrl = api.defaults.baseURL;
const originalProxy = api.defaults.proxy;

function signInAs(token: string | undefined) {
  if (!token) throw new Error("Missing temporary integration-test token.");
  api.defaults.headers.common.Cookie = "access_token=" + token;
  api.defaults.headers.common.Origin = "http://localhost:5173";
}

function formLesson(moduleId: string, name: string): Lesson {
  return {
    id: "",
    moduleId,
    name,
    learningObjectives: ["Understand the example"],
    description: {
      type: "doc",
      content: [{ type: "paragraph", content: [{ type: "text", text: "An example lesson." }] }],
    },
  };
}

describe.runIf(Boolean(testBaseUrl))("Existing frontend against real Content Service HTTP endpoints", () => {
  afterAll(() => {
    api.defaults.baseURL = originalBaseUrl;
    api.defaults.proxy = originalProxy;
    delete api.defaults.headers.common.Cookie;
    delete api.defaults.headers.common.Origin;
  });

  it("preserves authoring, published reading, assessment links, completion, and authorization", async () => {
    api.defaults.baseURL = testBaseUrl;
    api.defaults.proxy = false;
    delete api.defaults.headers.common.Cookie;
    await expect(getPublishedCourseModules(courseId)).rejects.toMatchObject({ response: { status: 401 } });

    signInAs(env.CONTENT_TEST_TEACHER_TOKEN);
    await createModule(courseId, "First module");
    await createModule(courseId, "Second module");

    let editorModules = await getPublishedCourseModules(courseId, undefined, true);
    expect(editorModules.canManage).toBe(true);
    expect(editorModules.courseTitle).toBe("Temporary content integration course");
    const first = editorModules.modules.find(module => module.name === "First module")!;
    const second = editorModules.modules.find(module => module.name === "Second module")!;
    const assessmentModule = editorModules.modules.find(module => module.name === "Assessment module")!;
    expect(first).toBeDefined();
    expect(second).toBeDefined();
    expect(assessmentModule).toBeDefined();
    expect(assessmentModule.items[0].kind).toBe("assessment");
    expect(editorModules.assessments[courseId].title).toBe("Temporary assessment");

    await renameModule(courseId, first.id, "Renamed module");
    await reorderModules(courseId, [second.id, assessmentModule.id, first.id]);
    editorModules = await getPublishedCourseModules(courseId, undefined, true);
    expect(editorModules.modules.map(module => module.id)).toEqual([second.id, assessmentModule.id, first.id]);
    expect(editorModules.modules.at(-1)?.name).toBe("Renamed module");
    const context = await getModuleEditorContext(courseId, first.id);
    expect(context.moduleName).toBe("Renamed module");

    const draft = await createDatabaseLesson(courseId, first.id, formLesson(first.id, "Draft lesson"), false);
    expect(draft.published).toBeNull();
    expect(draft.version).toBe(1);
    expect((await getLessonEditor(courseId, draft.id)).draft.name).toBe("Draft lesson");

    signInAs(env.CONTENT_TEST_STUDENT_TOKEN);
    const publishedBefore = await getPublishedCourseModules(courseId);
    expect(publishedBefore.canManage).toBe(false);
    expect(publishedBefore.modules.flatMap(module => module.items).some(item => item.lessonId === draft.id)).toBe(false);
    expect(Number.isFinite(Date.parse(publishedBefore.serverNow))).toBe(true);
    await expect(getPublishedCourseModules(courseId, undefined, true)).rejects.toMatchObject({ response: { status: 403 } });
    await expect(getLessonEditor(courseId, draft.id)).rejects.toMatchObject({ response: { status: 403 } });

    signInAs(env.CONTENT_TEST_TEACHER_TOKEN);
    const editable: Lesson = { ...formLesson(first.id, "Published lesson"), id: draft.id };
    const published = await saveDatabaseLesson(courseId, editable, draft.version, true);
    expect(published.version).toBe(2);
    expect(published.published?.name).toBe("Published lesson");
    const newerDraft = await saveDatabaseLesson(courseId, { ...editable, name: "Private draft changes" }, published.version, false);
    expect(newerDraft.draft.name).toBe("Private draft changes");
    expect(newerDraft.published?.name).toBe("Published lesson");
    await expect(saveDatabaseLesson(courseId, editable, draft.version, true)).rejects.toMatchObject({ response: { status: 409 } });

    const another = await createDatabaseLesson(courseId, second.id, formLesson(second.id, "Another published lesson"), true);
    await moveLesson(courseId, draft.id, first.id, second.id, 0);
    const updatedModules = await getPublishedCourseModules(courseId, undefined, true);
    const rows = updatedModules.modules.find(module => module.id === second.id)!.items;
    expect(rows.map(row => row.lessonId)).toEqual([draft.id, another.id]);
    await reorderItems(courseId, second.id, [rows[1].id, rows[0].id]);
    await deleteModule(courseId, first.id);

    // An untrusted browser origin cannot submit a cookie-authenticated write.
    api.defaults.headers.common.Origin = "http://127.0.0.1:9999";
    await expect(createModule(courseId, "Forbidden origin")).rejects.toMatchObject({ response: { status: 403 } });

    signInAs(env.CONTENT_TEST_STUDENT_TOKEN);
    const publishedModules = await getPublishedCourseModules(courseId);
    expect(publishedModules.modules.find(module => module.id === second.id)?.items.map(row => row.lessonId))
      .toEqual([another.id, draft.id]);
    expect(publishedModules.assessments[courseId].title).toBe("Temporary assessment");
    const lesson = await getPublishedLesson(courseId, draft.id);
    expect(lesson.content.name).toBe("Published lesson");
    expect(lesson.moduleId).toBe(second.id);
    expect(lesson.completed).toBe(false);

    await completeLesson(courseId, draft.id, true);
    expect((await getPublishedLesson(courseId, draft.id)).completed).toBe(true);
    expect((await getPublishedCourseModules(courseId)).completedLessonIds).toContain(draft.id);
    await completeLesson(courseId, another.id, true);
    const progress = (await api.get(`/v1/courses/${courseId}/content/progress`)).data;
    expect(progress).toMatchObject({ completedLessons: 2, totalLessons: 2, courseCompleted: true });
    await completeLesson(courseId, draft.id, false);
    expect((await getPublishedLesson(courseId, draft.id)).completed).toBe(false);

    signInAs(env.CONTENT_TEST_OUTSIDER_TOKEN);
    await expect(getPublishedCourseModules(courseId)).rejects.toMatchObject({ response: { status: 403 } });
    await expect(completeLesson(courseId, draft.id, true)).rejects.toMatchObject({ response: { status: 403 } });

    signInAs(env.CONTENT_TEST_TEACHER_TOKEN);
    // The existing teacher's "taught" flag still works without changing student progress.
    await completeLesson(courseId, draft.id, true);
    expect((await getPublishedLesson(courseId, draft.id)).completed).toBe(true);
    signInAs(env.CONTENT_TEST_STUDENT_TOKEN);
    expect((await getPublishedLesson(courseId, draft.id)).completed).toBe(false);

    signInAs(env.CONTENT_TEST_TEACHER_TOKEN);
    await deleteLesson(courseId, draft.id);
    await expect(getPublishedLesson(courseId, draft.id)).rejects.toMatchObject({ response: { status: 404 } });
    await deleteLesson(courseId, another.id);
    await deleteModule(courseId, second.id);
  }, 60_000);

  it("implements Project 3 versioned module, lesson and learner-progress contracts", async () => {
    api.defaults.baseURL = testBaseUrl;
    api.defaults.proxy = false;
    signInAs(env.CONTENT_TEST_TEACHER_TOKEN);
    const contentPath = `/v1/courses/${courseId}/content`;
    const modulesPath = `/v1/courses/${courseId}/modules`;
    const oldModules = (await getPublishedCourseModules(courseId, undefined, true)).modules;
    const created = await api.post<{ id: string }>(modulesPath, { name: "Versioned module" });
    expect(created.status).toBe(201);
    const moduleId = created.data.id;
    const another = await api.post<{ id: string }>(modulesPath, { name: "Versioned second module" });
    expect(another.status).toBe(201);
    const otherId = another.data.id;

    const order = [otherId, moduleId, ...oldModules.map(module => module.id)];
    const orderPath = `/v1/modules/${moduleId}/order`;
    expect((await api.patch(orderPath, { ids: order })).status).toBe(200);
    await expect(api.patch(orderPath, { ids: [moduleId, moduleId] }))
      .rejects.toMatchObject({ response: { status: 409 } });
    expect((await getPublishedCourseModules(courseId, undefined, true)).modules.map(module => module.id))
      .toEqual(order);

    const { name, learningObjectives, description } = formLesson(moduleId, "Versioned lesson");
    const lessonPath = `/v1/modules/${moduleId}/lessons`;
    const lesson = await api.post<{ id: string }>(lessonPath, {
      content: { name, learningObjectives, description }, publish: true,
    });
    expect(lesson.status).toBe(201);
    const lessonId = lesson.data.id;
    const publishedPath = `/v1/lessons/${lessonId}`;
    const progressPath = `${publishedPath}/progress`;
    const unknownId = globalThis.crypto.randomUUID();
    await expect(api.get(`/v1/lessons/${unknownId}`)).rejects.toMatchObject({ response: { status: 404 } });
    await expect(api.get("/v1/lessons/not-a-uuid")).rejects.toMatchObject({ response: { status: 400 } });
    await expect(api.post(`/v1/modules/${unknownId}/lessons`, {
      content: { name, learningObjectives, description }, publish: true,
    })).rejects.toMatchObject({ response: { status: 404 } });
    await expect(api.patch(`/v1/modules/${unknownId}/order`, { ids: order }))
      .rejects.toMatchObject({ response: { status: 404 } });
    await expect(api.put(progressPath, { completed: true })).rejects.toMatchObject({ response: { status: 403 } });

    delete api.defaults.headers.common.Cookie;
    await expect(api.get(contentPath)).rejects.toMatchObject({ response: { status: 401 } });
    await expect(api.get(publishedPath)).rejects.toMatchObject({ response: { status: 401 } });
    await expect(api.put(progressPath, { completed: true })).rejects.toMatchObject({ response: { status: 401 } });
    await expect(api.post(modulesPath, { name: "Unauthorized module" })).rejects.toMatchObject({ response: { status: 401 } });

    signInAs(env.CONTENT_TEST_OUTSIDER_TOKEN);
    await expect(api.get(contentPath)).rejects.toMatchObject({ response: { status: 403 } });
    await expect(api.get(publishedPath)).rejects.toMatchObject({ response: { status: 403 } });
    await expect(api.put(progressPath, { completed: true })).rejects.toMatchObject({ response: { status: 403 } });

    signInAs(env.CONTENT_TEST_STUDENT_TOKEN);
    await expect(api.post(modulesPath, { name: "Student cannot author" })).rejects.toMatchObject({ response: { status: 403 } });
    await expect(api.patch(orderPath, { ids: order })).rejects.toMatchObject({ response: { status: 403 } });
    await expect(api.post(lessonPath, { content: { name, learningObjectives, description }, publish: true }))
      .rejects.toMatchObject({ response: { status: 403 } });
    expect((await api.get(contentPath)).status).toBe(200);
    expect((await api.get(publishedPath)).data.content.name).toBe(name);
    await expect(api.put(progressPath, { completed: null })).rejects.toMatchObject({ response: { status: 400 } });
    await expect(api.put(`/v1/lessons/${unknownId}/progress`, { completed: true }))
      .rejects.toMatchObject({ response: { status: 404 } });
    const done = await api.put(progressPath, { completed: true });
    expect(done.status).toBe(200);
    expect(done.data).toMatchObject({ lessonId, courseId, completed: true, status: "COMPLETED",
      completedLessons: 1, totalLessons: 1, courseCompleted: true });
    const retry = await api.put(progressPath, { completed: true });
    expect(retry.data).toEqual(done.data);
    expect((await api.get(`${contentPath}/progress`)).data).toMatchObject({
      completedLessonIds: [lessonId], completedLessons: 1, totalLessons: 1, courseCompleted: true,
    });
    const undone = await api.put(progressPath, { completed: false });
    expect(undone.data).toMatchObject({ completed: false, status: "NOT_STARTED", courseCompleted: false });
    expect((await api.get(publishedPath)).data.completed).toBe(false);

    signInAs(env.CONTENT_TEST_TEACHER_TOKEN);
    await deleteLesson(courseId, lessonId);
    await deleteModule(courseId, moduleId);
    await deleteModule(courseId, otherId);
  }, 60_000);
});
