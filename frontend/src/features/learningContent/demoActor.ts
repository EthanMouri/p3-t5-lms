/** @file Reuses the team's temporary identities without claiming a real login exists. */
import { getCurrentUser } from "../../currentUser";
import type { Role } from "../../types";
import type { LearningActor } from "./learningContent";

/** Teacher demo owns course 8; replace this adapter with authenticated course ownership later. */
export function getLearningDemoActor(role: Role): LearningActor {
  const user = getCurrentUser(role);
  return {
    id: user.id,
    role,
    teachingCourseIds: role === "teacher" ? [8] : [],
  };
}
