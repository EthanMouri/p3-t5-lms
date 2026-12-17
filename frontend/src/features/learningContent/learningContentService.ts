/** @file Provides isolated browser persistence until module/lesson APIs are available. */
import type {
  CourseModule,
  CourseModuleId,
  CourseModuleItem,
} from "../../interfaces/Modules/CourseModule";
import type { Lesson } from "../../interfaces/Lessons/Lesson";
import { sampleCourseModule } from "../../data/sampleCourseModule";
import { sampleLesson } from "../../data/sampleLesson";
import { getCourses } from "../../services/courseService";
import { getExternalModuleItems } from "./externalContent";
import {
  canManageCourse,
  moduleItemKey,
  sameModuleId,
} from "./learningContent";
import type {
  CourseContent,
  LearningActor,
  LessonRecord,
} from "./learningContent";
import { validateLesson } from "./validateLesson";

export const learningContentStorageKey = "revature-lms.module3.demo.v1";
type LearningStore = { modules: CourseModule[]; lessons: LessonRecord[] };

/** Persists only Module 3 data, leaving enrollment, assessments, and notifications untouched. */
function writeStore(store: LearningStore) {
  localStorage.setItem(learningContentStorageKey, JSON.stringify(store));
}

/** Adds references from external features, including relationships missing from the saved item list. */
async function readStore(): Promise<LearningStore> {
  if (import.meta.env.VITE_USE_MOCK === "false")
    throw new Error(
      "Module and lesson APIs are not connected yet. This checkpoint uses browser demo storage.",
    );
  const saved = localStorage.getItem(learningContentStorageKey);
  let store: LearningStore;
  if (saved) {
    try {
      store = JSON.parse(saved) as LearningStore;
    } catch {
      throw new Error(
        "Saved module data could not be read. Your saved data has not been replaced.",
      );
    }
    if (!Array.isArray(store.modules) || !Array.isArray(store.lessons))
      throw new Error("Saved module data has an unsupported format.");
  } else
    store = {
      modules: [structuredClone(sampleCourseModule)],
      lessons: [
        {
          courseId: sampleCourseModule.courseId,
          draft: structuredClone(sampleLesson),
          published: structuredClone(sampleLesson),
        },
      ],
    };
  let changed = !saved;
  for (const item of await getExternalModuleItems()) {
    let module = store.modules.find(
      (module) =>
        module.courseId === item.courseId &&
        sameModuleId(module.id, item.moduleId),
    );
    if (!module) {
      module = {
        id: item.moduleId,
        courseId: item.courseId,
        name: String(item.moduleId)
          .replaceAll("-", " ")
          .replace(/^./, (first) => first.toUpperCase()),
        position: store.modules.filter(
          (module) => module.courseId === item.courseId,
        ).length,
        items: [],
      };
      store.modules.push(module);
      changed = true;
    }
    if (
      !module.items.some(
        (reference) =>
          moduleItemKey(reference) === moduleItemKey(item.reference),
      )
    ) {
      module.items.push(item.reference);
      changed = true;
    }
  }
  if (changed) writeStore(store);
  return store;
}

/** Central permission guard; real deployments also need server authorization. */
function requireManager(actor: LearningActor, courseId: number) {
  if (!canManageCourse(actor, courseId))
    throw new Error("You cannot manage this course.");
}
/** Resolves a module within its course, preventing cross-course edits. */
function findModule(
  store: LearningStore,
  courseId: number,
  id: CourseModuleId,
): CourseModule {
  const module = store.modules.find(
    (module) => module.courseId === courseId && sameModuleId(module.id, id),
  );
  if (!module) throw new Error("Module not found in this course.");
  return module;
}
/** Checks course existence through the team's existing course service. */
async function requireCourse(courseId: number) {
  const course = (await getCourses()).find((course) => course.id === courseId);
  if (!course) throw new Error("Course not found.");
  return course;
}
/** Loads a course; students receive only published lesson snapshots. */
export async function loadCourseContent(
  actor: LearningActor,
  courseId: number,
): Promise<CourseContent> {
  const course = await requireCourse(courseId);
  const store = await readStore();
  const modules = store.modules
    .filter((module) => module.courseId === courseId)
    .sort((a, b) => a.position - b.position);
  const lessons = store.lessons.filter(
    (record) =>
      record.courseId === courseId &&
      modules.some((module) => sameModuleId(module.id, record.draft.moduleId)),
  );
  return {
    courseTitle: course.title,
    modules,
    lessons: canManageCourse(actor, courseId)
      ? lessons
      : lessons.flatMap((record) =>
          record.published
            ? [
                {
                  courseId,
                  draft: record.published,
                  published: record.published,
                },
              ]
            : [],
        ),
    externalItems: (await getExternalModuleItems()).filter(
      (item) => item.courseId === courseId,
    ),
  };
}
/** Creates an empty named module; its contents are added separately. */
export async function createCourseModule(
  actor: LearningActor,
  courseId: number,
  name: string,
) {
  requireManager(actor, courseId);
  await requireCourse(courseId);
  if (!name.trim()) throw new Error("Enter a module name.");
  const store = await readStore();
  store.modules.push({
    id: crypto.randomUUID(),
    courseId,
    name: name.trim(),
    position: store.modules.filter((module) => module.courseId === courseId)
      .length,
    items: [],
  });
  writeStore(store);
}
/** Renames a module without touching its content. */
export async function renameCourseModule(
  actor: LearningActor,
  courseId: number,
  id: CourseModuleId,
  name: string,
) {
  requireManager(actor, courseId);
  if (!name.trim()) throw new Error("Enter a module name.");
  const store = await readStore();
  findModule(store, courseId, id).name = name.trim();
  writeStore(store);
}
/** Refuses deletion if references, lessons, or externally registered content still exist. */
export async function deleteCourseModule(
  actor: LearningActor,
  courseId: number,
  id: CourseModuleId,
) {
  requireManager(actor, courseId);
  const store = await readStore();
  const module = findModule(store, courseId, id);
  if (
    module.items.length ||
    store.lessons.some(
      (record) =>
        record.courseId === courseId && sameModuleId(record.draft.moduleId, id),
    ) ||
    (await getExternalModuleItems()).some(
      (item) => item.courseId === courseId && sameModuleId(item.moduleId, id),
    )
  )
    throw new Error("Remove this module's content before deleting the module.");
  store.modules = store.modules.filter((entry) => entry !== module);
  store.modules
    .filter((entry) => entry.courseId === courseId)
    .sort((a, b) => a.position - b.position)
    .forEach((entry, index) => {
      entry.position = index;
    });
  writeStore(store);
}
/** Accepts only a complete permutation so reordering cannot lose or duplicate content. */
export async function reorderModuleItems(
  actor: LearningActor,
  courseId: number,
  id: CourseModuleId,
  items: CourseModuleItem[],
) {
  requireManager(actor, courseId);
  const store = await readStore();
  const module = findModule(store, courseId, id);
  const previous = module.items.map(moduleItemKey).sort();
  const next = items.map(moduleItemKey).sort();
  if (
    new Set(next).size !== next.length ||
    JSON.stringify(previous) !== JSON.stringify(next)
  )
    throw new Error(
      "The module changed. Reload before reordering its content.",
    );
  module.items = items;
  writeStore(store);
}
/** Saves a draft separately, or publishes a validated copy for students. */
export async function saveLesson(
  actor: LearningActor,
  courseId: number,
  moduleId: CourseModuleId,
  lesson: Lesson,
  publish: boolean,
) {
  requireManager(actor, courseId);
  const errors = validateLesson(lesson);
  if (errors.length) throw new Error(errors.join(" "));
  const store = await readStore();
  const module = findModule(store, courseId, moduleId);
  if (!sameModuleId(lesson.moduleId, module.id))
    throw new Error("The lesson belongs to a different module.");
  let record = store.lessons.find((record) => record.draft.id === lesson.id);
  if (
    record &&
    (record.courseId !== courseId ||
      !sameModuleId(record.draft.moduleId, module.id))
  )
    throw new Error("The lesson belongs to a different module.");
  const draft = structuredClone({
    ...lesson,
    name: lesson.name.trim(),
    learningObjectives: lesson.learningObjectives.map((text) => text.trim()),
  });
  if (record) record.draft = draft;
  else {
    record = { courseId, draft, published: null };
    store.lessons.push(record);
  }
  if (publish) record.published = structuredClone(draft);
  if (
    !module.items.some(
      (item) => item.kind === "lesson" && item.lessonId === lesson.id,
    )
  )
    module.items.push({ kind: "lesson", lessonId: lesson.id });
  writeStore(store);
}
/** Deletes one explicitly selected lesson and its reference; it never deletes a module. */
export async function deleteLesson(
  actor: LearningActor,
  courseId: number,
  moduleId: CourseModuleId,
  lessonId: string,
) {
  requireManager(actor, courseId);
  const store = await readStore();
  const module = findModule(store, courseId, moduleId);
  const record = store.lessons.find(
    (record) =>
      record.courseId === courseId &&
      record.draft.id === lessonId &&
      sameModuleId(record.draft.moduleId, module.id),
  );
  if (!record) throw new Error("Lesson not found in this module.");
  store.lessons = store.lessons.filter((entry) => entry !== record);
  module.items = module.items.filter(
    (item) => item.kind !== "lesson" || item.lessonId !== lessonId,
  );
  writeStore(store);
}

/** Saves a complete module order; rejects missing, duplicate, or foreign module IDs. */
export async function reorderCourseModules(
  actor: LearningActor,
  courseId: number,
  ids: CourseModuleId[],
) {
  requireManager(actor, courseId);
  const store = await readStore();
  const modules = store.modules.filter(
    (module) => module.courseId === courseId,
  );
  const previous = modules.map((module) => String(module.id)).sort();
  const next = ids.map(String);
  if (
    new Set(next).size !== next.length ||
    JSON.stringify(previous) !== JSON.stringify([...next].sort())
  ) {
    throw new Error("The module list changed. Reload before reordering it.");
  }
  ids.forEach((id, position) => {
    findModule(store, courseId, id).position = position;
  });
  writeStore(store);
}

/** Moves a lesson reference and both snapshot locations in one browser-storage write. */
export async function moveLessonToModule(
  actor: LearningActor,
  courseId: number,
  sourceId: CourseModuleId,
  targetId: CourseModuleId,
  lessonId: string,
  targetIndex?: number,
) {
  requireManager(actor, courseId);
  const store = await readStore();
  const source = findModule(store, courseId, sourceId);
  const target = findModule(store, courseId, targetId);
  const record = store.lessons.find(
    (record) =>
      record.courseId === courseId &&
      record.draft.id === lessonId &&
      sameModuleId(record.draft.moduleId, source.id),
  );
  const sourceIndex = source.items.findIndex(
    (item) => item.kind === "lesson" && item.lessonId === lessonId,
  );
  if (!record || sourceIndex < 0)
    throw new Error(
      "The lesson moved or was deleted. Reload before moving it.",
    );
  if (
    source !== target &&
    target.items.some(
      (item) => item.kind === "lesson" && item.lessonId === lessonId,
    )
  )
    throw new Error("The destination already contains this lesson.");
  if (
    targetIndex !== undefined &&
    (!Number.isInteger(targetIndex) ||
      targetIndex < 0 ||
      targetIndex > target.items.length)
  )
    throw new Error("Choose a valid position in the destination module.");
  const requestedIndex = targetIndex ?? target.items.length;
  // Row drop markers mean "before this row"; removing an earlier item shifts that row left.
  const insertionIndex = source === target && sourceIndex < requestedIndex
    ? requestedIndex - 1
    : requestedIndex;
  const [reference] = source.items.splice(sourceIndex, 1);
  target.items.splice(
    Math.min(insertionIndex, target.items.length),
    0,
    reference,
  );
  record.draft.moduleId = target.id;
  // Moving must not publish draft text. Only the published copy's location changes.
  if (record.published) record.published.moduleId = target.id;
  writeStore(store);
}
