import { courseAPIService, type CreateClassInput } from '../api/CourseAPIService';
import type { Course } from '../types';

export type CreateCourseInput = CreateClassInput;

export async function getCourses(): Promise<Course[]> {
  return normalizeCourses(await courseAPIService.getEnrolledCourses());
}

export async function getTeachingCourses(): Promise<Course[]> {
  return normalizeCourses(await courseAPIService.getTeachingCourses());
}

export async function getCourseCatalog(): Promise<Course[]> {
  return normalizeCourses(await courseAPIService.getCourseCatalog());
}

function normalizeCourses(courses: Awaited<ReturnType<typeof courseAPIService.getCourseCatalog>>): Course[] {
  return courses.map((course) => ({
    ...course,
    description: course.description ?? undefined,
    startDate: new Date(`${course.startDate}T00:00:00`),
    endDate: new Date(`${course.endDate}T00:00:00`),
  }));
}

export async function createCourse(input: CreateCourseInput): Promise<Course> {
  const created = await courseAPIService.createClass(input);
  return {
    ...created,
    description: created.description ?? undefined,
    startDate: new Date(`${created.startDate}T00:00:00`),
    endDate: new Date(`${created.endDate}T00:00:00`),
  };
}
