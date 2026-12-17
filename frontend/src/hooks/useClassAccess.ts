import { useEffect, useState } from 'react';
import { getCourseCatalog, getCourses } from '../services/courseService';

interface ClassAccess {
  title?: string;
  description?: string;
  /** True when the current student is enrolled in this class. */
  isEnrolled: boolean;
}

/**
 * Class metadata the modules response doesn't carry: the title/description
 * (read from the public catalogue, so they show even when the student isn't
 * enrolled) and whether the student is enrolled (to gate the review form).
 * Enrollment errors resolve to `false` — teachers/admins simply can't review.
 */
export function useClassAccess(courseId: number): ClassAccess {
  const [access, setAccess] = useState<ClassAccess>({ isEnrolled: false });

  useEffect(() => {
    if (!Number.isInteger(courseId) || courseId <= 0) return;
    let active = true;

    const catalog = getCourseCatalog();
    const enrolled = getCourses().catch(() => []);

    Promise.all([catalog, enrolled])
      .then(([catalogCourses, enrolledCourses]) => {
        if (!active) return;
        const course = catalogCourses.find((c) => c.id === courseId);
        setAccess({
          title: course?.title,
          description: course?.description,
          isEnrolled: enrolledCourses.some((c) => c.id === courseId),
        });
      })
      .catch(() => {
        if (active) setAccess({ isEnrolled: false });
      });

    return () => {
      active = false;
    };
  }, [courseId]);

  return access;
}
