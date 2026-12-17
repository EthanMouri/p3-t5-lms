import { afterEach, describe, expect, it, vi } from 'vitest';
import type { Course } from '../../types';
import { getClassSyllabus } from './classSyllabusService';

afterEach(() => {
  vi.restoreAllMocks();
});

const course: Course = {
  id: 42,
  title: 'Java Basics',
  description: 'Learn Java',
  category: 'Development',
  instructor: 'Taylor Teacher',
  lessons: 12,
  durationHours: 8,
  isActive: true,
  startDate: new Date('2026-01-01T00:00:00'),
  endDate: new Date('2027-01-01T00:00:00'),
  theme: ['#0369a1', '#164e63'],
};

describe('class syllabus service', () => {
  it('builds a syllabus from the loaded class without requesting a missing backend route', () => {
    const fetch = vi.spyOn(globalThis, 'fetch');

    const syllabus = getClassSyllabus(course);

    expect(syllabus.class_id).toBe(course.id);
    expect(syllabus.lessonCount).toBe(course.lessons);
    expect(fetch).not.toHaveBeenCalled();
  });
});
