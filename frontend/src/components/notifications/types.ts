import type { Role } from '../../types';

export interface CurrentUser {
  id: number;
  role: Role;
}

/** Matches NotificationType.java */
export type NotificationType =
  | 'ASSESSMENT_SCORE' // automatic, when a grade is posted
  | 'ENROLLMENT'        // automatic, when a student is enrolled
  | 'ANNOUNCEMENT'
  | 'COURSE_UPDATE'
  | 'REMINDER';

/** Types teachers and admins can send by hand. */
export type CreatableType = Exclude<NotificationType, 'ASSESSMENT_SCORE' | 'ENROLLMENT'>;

/** Matches AudienceType.java */
export type AudienceType = 'USER' | 'CLASS' | 'ROLE' | 'ALL';

/** One item in a user's inbox (GET /api/v1/notifications). */
export interface AppNotification {
  id: number;
  title: string;
  message: string;
  type: NotificationType;
  createdAt: Date;
  read: boolean;
}

/** One item in a teacher/admin's sent list (GET /api/v1/notifications/sent). */
export interface SentNotification {
  id: number;
  title: string;
  message: string;
  type: NotificationType;
  audienceType: AudienceType;
  targetUserId: number | null;
  targetClassId: number | null;
  targetRole: string | null;
  createdAt: Date;
  recipientCount: number;
  readCount: number;
}

/** Body of POST /api/v1/notifications. Set only the target that matches audienceType. */
export interface CreateNotificationInput {
  title: string;
  message: string;
  type: CreatableType;
  audienceType: AudienceType;
  targetUserId?: number;
  targetClassId?: number;
  targetRole?: string;
}

/** What the create form needs for its course dropdown. */
export interface CourseOption {
  id: number;
  title: string;
}
