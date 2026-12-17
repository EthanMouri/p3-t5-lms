import { describe, expect, it } from "vitest";
import {
  courseModulesPath,
  lessonEditorPath,
  lessonViewPath,
} from "./learningContent";

describe("shared course-content paths", () => {
  it("uses dashboard routes without role-specific URL segments", () => {
    expect(courseModulesPath(42)).toBe("/dashboard/courses/42/modules");
    expect(lessonEditorPath(42, "module 1")).toBe(
      "/dashboard/courses/42/modules/module%201/lessons/new",
    );
    expect(lessonEditorPath(42, "module-1", "lesson 1")).toBe(
      "/dashboard/courses/42/modules/module-1/lessons/lesson%201/edit",
    );
    expect(lessonViewPath(42, "lesson 1")).toBe(
      "/dashboard/courses/42/lessons/lesson%201",
    );
  });
});
