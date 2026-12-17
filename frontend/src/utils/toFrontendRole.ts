/** @file Maps the real account's uppercase role to the existing frontend route format. */
import type { User } from "../interfaces/User";
import type { Role } from "../types";

/** Converts naming only; the backend remains responsible for authorization. */
export function toFrontendRole(role: User["role"]): Role {
  const roles: Record<User["role"], Role> = {
    STUDENT: "student", TEACHER: "teacher", ADMIN: "admin",
  };
  return roles[role];
}
