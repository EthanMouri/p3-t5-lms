import { afterEach, describe, expect, it, vi } from 'vitest';

vi.mock('./axios', () => ({
  default: { get: vi.fn(), post: vi.fn() },
}));

import api from './axios';
import type { CourseApiResponse, CreateClassInput } from './CourseAPIService';
import { courseAPIService } from './CourseAPIService';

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

/** Builds the minimal Axios-shaped response the service reads (`response.data`). */
const respond = <T>(data: T) =>
  ({ data }) as unknown as Awaited<ReturnType<typeof api.get>>;

describe('CourseAPIService', () => {
  it('posts a new class to the classes endpoint and returns the created course', async () => {
    const input: CreateClassInput = {
      title: 'Intro to Java',
      description: 'Learn Java',
      category: 'Development',
      lessonCount: 10,
      durationHours: 8,
      startDate: '2026-01-01',
      endDate: '2026-06-01',
    };
    vi.mocked(api.post).mockResolvedValue(respond(raw));

    const result = await courseAPIService.createClass(input);

    expect(api.post).toHaveBeenCalledWith('classes', input);
    expect(result).toEqual(raw);
  });

  it('reads the catalogue from the courses endpoint', async () => {
    vi.mocked(api.get).mockResolvedValue(respond([raw]));

    const result = await courseAPIService.getCourseCatalog();

    expect(api.get).toHaveBeenCalledWith('courses');
    expect(result).toEqual([raw]);
  });

  it('reads enrolled and teaching courses from their own endpoints', async () => {
    vi.mocked(api.get).mockResolvedValue(respond([raw]));

    await courseAPIService.getEnrolledCourses();
    expect(api.get).toHaveBeenCalledWith('classes/enrolled');

    await courseAPIService.getTeachingCourses();
    expect(api.get).toHaveBeenCalledWith('classes/teaching');
  });
});
