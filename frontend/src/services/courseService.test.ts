import { afterEach, describe, expect, it, vi } from 'vitest';
import type { CourseApiResponse } from '../api/CourseAPIService';
import { courseAPIService } from '../api/CourseAPIService';
import {
  createCourse,
  getCourseCatalog,
  getCourses,
  getTeachingCourses,
} from './courseService';

vi.mock('../api/CourseAPIService', () => ({
  courseAPIService: {
    getEnrolledCourses: vi.fn(),
    getTeachingCourses: vi.fn(),
    getCourseCatalog: vi.fn(),
    createClass: vi.fn(),
  },
}));

afterEach(() => {
  vi.clearAllMocks();
});

const raw: CourseApiResponse = {
  id: 7,
  title: 'Intro to Java',
  description: 'Learn Java',
  category: 'Development',
  instructor: 'Taylor Teacher',
  lessons: 10,
  durationHours: 8,
  isActive: true,
  startDate: '2026-01-01',
  endDate: '2026-06-01',
  theme: ['#0369a1', '#164e63'],
};

describe('courseService normalization', () => {
  it('turns the API date strings into local Date objects', async () => {
    vi.mocked(courseAPIService.getEnrolledCourses).mockResolvedValue([raw]);

    const [course] = await getCourses();

    expect(course.startDate).toBeInstanceOf(Date);
    expect(course.endDate).toBeInstanceOf(Date);
    expect(course.startDate.getTime()).toBe(
      new Date('2026-01-01T00:00:00').getTime(),
    );
    expect(course.endDate.getTime()).toBe(
      new Date('2026-06-01T00:00:00').getTime(),
    );
  });

  it('coerces a null description to undefined', async () => {
    vi.mocked(courseAPIService.getCourseCatalog).mockResolvedValue([
      { ...raw, description: null as unknown as string },
    ]);

    const [course] = await getCourseCatalog();

    expect(course.description).toBeUndefined();
  });

  it('reads enrolled, teaching, and catalog courses from the matching endpoints', async () => {
    vi.mocked(courseAPIService.getEnrolledCourses).mockResolvedValue([raw]);
    vi.mocked(courseAPIService.getTeachingCourses).mockResolvedValue([raw]);
    vi.mocked(courseAPIService.getCourseCatalog).mockResolvedValue([raw]);

    await getCourses();
    await getTeachingCourses();
    await getCourseCatalog();

    expect(courseAPIService.getEnrolledCourses).toHaveBeenCalledTimes(1);
    expect(courseAPIService.getTeachingCourses).toHaveBeenCalledTimes(1);
    expect(courseAPIService.getCourseCatalog).toHaveBeenCalledTimes(1);
  });
});

describe('createCourse', () => {
  const input = {
    title: 'Intro to Java',
    description: 'Learn Java',
    category: 'Development',
    lessonCount: 10,
    durationHours: 8,
    startDate: '2026-01-01',
    endDate: '2026-06-01',
  };

  it('sends the input to createClass and normalizes the returned dates', async () => {
    vi.mocked(courseAPIService.createClass).mockResolvedValue(raw);

    const course = await createCourse(input);

    expect(courseAPIService.createClass).toHaveBeenCalledWith(input);
    expect(course.startDate).toBeInstanceOf(Date);
    expect(course.startDate.getTime()).toBe(
      new Date('2026-01-01T00:00:00').getTime(),
    );
    expect(course.title).toBe('Intro to Java');
  });

  it('coerces a null description on the created course to undefined', async () => {
    vi.mocked(courseAPIService.createClass).mockResolvedValue({
      ...raw,
      description: null as unknown as string,
    });

    const course = await createCourse(input);

    expect(course.description).toBeUndefined();
  });
});
