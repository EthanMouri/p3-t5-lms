import type { Course } from '../../types';
import type {
  ClassSyllabus,
  SyllabusAssessment,
  SyllabusLesson,
} from './classSyllabus';

/** Lesson phases cycled to give a generated syllabus a little texture. */
const LESSON_PHASES = [
  'Orientation & Setup',
  'Core Concepts',
  'Hands-On Practice',
  'Deep Dive',
  'Patterns & Pitfalls',
  'Case Study',
  'Review & Q&A',
  'Capstone Prep',
];

/** The assessment arc every class follows (points + due offsets vary by step). */
const ASSESSMENT_BLUEPRINT: ReadonlyArray<Omit<SyllabusAssessment, 'id'>> = [
  { title: 'Knowledge Check Quiz', type: 'Quiz', points: 20, dueOffsetDays: 7 },
  { title: 'Guided Lab', type: 'Lab', points: 30, dueOffsetDays: 21 },
  { title: 'Midpoint Project', type: 'Project', points: 50, dueOffsetDays: 42 },
  { title: 'Reflection Essay', type: 'Essay', points: 25, dueOffsetDays: 56 },
  { title: 'Final Capstone', type: 'Project', points: 100, dueOffsetDays: 80 },
];

const MAX_LESSONS_SHOWN = 10;

/** Builds the current syllabus preview from the class's catalog data. */
function buildSyllabus(course: Course): ClassSyllabus {
  const shown = Math.min(course.lessons, MAX_LESSONS_SHOWN);
  const lessons: SyllabusLesson[] = Array.from({ length: shown }, (_, i) => ({
    id: i + 1,
    title: `Lesson ${i + 1} · ${LESSON_PHASES[i % LESSON_PHASES.length]}`,
    durationMinutes: 20 + ((i * 10) % 40),
  }));

  const assessments: SyllabusAssessment[] = ASSESSMENT_BLUEPRINT.map((a, i) => ({
    id: i + 1,
    ...a,
  }));

  const totalPoints = assessments.reduce((sum, a) => sum + a.points, 0);

  return {
    class_id: course.id,
    lessonCount: course.lessons,
    totalPoints,
    lessons,
    assessments,
  };
}

/**
 * Builds a class's syllabus preview. The backend does not expose a syllabus
 * endpoint yet, so use the already-loaded catalog record instead of requesting
 * a route that would return 404.
 */
export function getClassSyllabus(course: Course): ClassSyllabus {
  return buildSyllabus(course);
}
