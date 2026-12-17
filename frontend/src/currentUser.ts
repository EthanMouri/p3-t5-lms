import type { CurrentUser } from './components/notifications/types';
import type { Role } from './types';

/*
 * TEMPORARY until login (Module 1) exists.
 *
 * Once login works, replace getCurrentUser() with one that reads the logged-in
 * user (e.g. from the JWT or a /api/v1/users/me call) and save the token under
 * localStorage "token". The notification service already sends it if present.
 */
const DEV_USER_IDS: Record<Role, number> = { student: 1, teacher: 2, admin: 3 };

export function getCurrentUser(role: Role): CurrentUser {
  return { id: DEV_USER_IDS[role], role };
}

export function getAuthToken(): string | null {
  try {
    return localStorage.getItem('token');
  } catch {
    return null;
  }
}