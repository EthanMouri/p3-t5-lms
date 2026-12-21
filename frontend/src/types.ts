export type CourseCategory =
    'Example'
  | 'Design'
  | 'Development'
  | 'Data Science'
  | 'Cloud'
  | 'Business'
  | 'Marketing'
  | 'Security'
  ;

export interface Course {
  id: number;
  title: string;
  description?: string;
  category: CourseCategory;
  instructor: string;
  lessons: number;
  durationHours: number;
  isActive: boolean;
  courseStatus?: "DRAFT" | "PUBLISHED" | "ARCHIVED";
  teacherId?: number;
  startDate: Date;
  endDate: Date;
  /** Two colors used to paint the card thumbnail gradient */
  theme: [string, string];
}

export type NavKey = 'courses' | 'programs' | 'instructors' | 'schedule';

export type Role = 'student' | 'teacher' | 'admin';