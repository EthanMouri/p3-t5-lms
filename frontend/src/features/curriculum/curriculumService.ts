import { curriculumAPIService } from '../../api/CurriculumAPIService';
import { getCourseCatalog } from '../../services/courseService';
import type { Course } from '../../types';
import { seedCurricula } from './curriculumData';
import type { Curriculum, NewCurriculum } from './curriculum';

/**
 * Loads/creates curricula. Uses mock data + localStorage by default (demo mode,
 * same trick as features/assessments); set VITE_USE_MOCK=false to call the backend.
 * Mirrors services/courseService.ts and features/assessments/assessmentApi.ts.
 */
const USE_MOCK = import.meta.env.VITE_USE_MOCK !== 'false';
const storageKey = 'revature-lms.curriculum.demo.v1';

// Card gradients cycled through for newly-created curricula.
const createdThemes: [string, string][] = [
  ['#a5b4fc', '#4f46e5'],
  ['#fcd34d', '#d97706'],
  ['#5eead4', '#0d9488'],
  ['#f9a8d4', '#db2777'],
];

function readCreated(): Curriculum[] {
  const saved = localStorage.getItem(storageKey);
  return saved ? (JSON.parse(saved) as Curriculum[]) : [];
}

function saveCreated(items: Curriculum[]) {
  localStorage.setItem(storageKey, JSON.stringify(items));
}

/** All curricula: seed programs plus any created in this browser (demo persistence). */
export async function getCurricula(): Promise<Curriculum[]> {
  if (!USE_MOCK) {
    return curriculumAPIService.getCurricula();
  }
  return [...seedCurricula, ...readCreated()];
}

export async function getCurriculum(id: number): Promise<Curriculum | undefined> {
  const all = await getCurricula();
  return all.find((curriculum) => curriculum.id === id);
}

/** Resolves a curriculum's course IDs into full Course objects, preserving order. */
export async function getCurriculumCourses(curriculum: Curriculum): Promise<Course[]> {
  const courses = await getCourseCatalog();
  return curriculum.courseIds
    .map((id) => courses.find((course) => course.id === id))
    .filter((course): course is Course => course !== undefined);
}

export async function createCurriculum(input: NewCurriculum): Promise<Curriculum> {
  if (!USE_MOCK) {
    return curriculumAPIService.createCurriculum(input);
  }

  const created = readCreated();
  const all = [...seedCurricula, ...created];
  const nextId = Math.max(0, ...all.map((curriculum) => curriculum.id)) + 1;
  const curriculum: Curriculum = {
    id: nextId,
    theme: createdThemes[nextId % createdThemes.length],
    ...input,
  };
  saveCreated([...created, curriculum]);
  return curriculum;
}
