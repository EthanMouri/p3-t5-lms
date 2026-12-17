/** Exact boundaries shared by the module score chips and availability controls. */
import { describe, it, expect } from "vitest";
import {
  scoreBand,
  availability,
  formatAssessmentScore,
  assessmentEditorPath,
} from "./assessment";
describe("assessment display rules", () => {
  it("keeps 65, 80, and 90 in the intended color bands", () => {
    expect(
      [64, 65, 79, 80, 89, 90, 100].map((n) =>
        scoreBand({ earnedPoints: n, totalPoints: 100 }),
      ),
    ).toEqual([
      "red",
      "yellow",
      "yellow",
      "light-green",
      "light-green",
      "dark-green",
      "dark-green",
    ]);
  });
  it("opens at start and closes exactly at due", () => {
    const a = {
      startAt: "2026-12-06T12:00:00Z",
      dueAt: "2026-12-06T13:00:00Z",
    };
    expect(availability(a, Date.parse(a.startAt) - 1)).toBe("future");
    expect(availability(a, Date.parse(a.startAt))).toBe("open");
    expect(availability(a, Date.parse(a.dueAt))).toBe("closed");
  });
  it("uses a fraction and percentage and course/module-scoped editor routes", () => {
    expect(formatAssessmentScore({ earnedPoints: 3, totalPoints: 4 })).toBe(
      "3/4 (75%)",
    );
    expect(assessmentEditorPath(2, "module x", 7)).toBe(
      "/dashboard/courses/2/modules/module%20x/assessments/7/edit",
    );
  });
});
