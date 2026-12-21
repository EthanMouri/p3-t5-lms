import { courseAPIService, type CreateClassInput } from '../api/CourseAPIService';
import type { Course } from '../types';
import api from '../api/axios';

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

export async function getManagementCourses(): Promise<Course[]> {
  return normalizeCourses((await api.get<Awaited<ReturnType<typeof courseAPIService.getCourseCatalog>>>('classes/management')).data);
}

export async function saveCourseDraft(input: CreateCourseInput, id?: number): Promise<Course> {
  const response = id === undefined ? await api.post('v1/courses', input) : await api.put(`v1/courses/${id}`, input);
  const key = response.data.classId as number;
  const course = (await getManagementCourses()).find(c => c.id === key);
  if (!course) throw new Error('Course saved. Refresh the dashboard to see it.');
  return course;
}

export async function changeCourseStatus(id: number, action: 'publish' | 'archive'): Promise<void> {
  await api.patch(`v1/courses/${id}/${action}`);
}
