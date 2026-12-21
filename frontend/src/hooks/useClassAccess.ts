import { useEffect, useState } from 'react';
import { getCourseCatalog, getCourses, getManagementCourses } from '../services/courseService';

import { useAuth } from './useAuth';

interface ClassAccess {
  error?: string;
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
  const {user}=useAuth();
  const role=user?.role;
  const userId=user?.userId;
  const [access, setAccess] = useState<ClassAccess>({ isEnrolled: false });

  useEffect(() => {
    if (!role || !Number.isInteger(courseId) || courseId <= 0) return;
    let active = true;

    const catalog = role === "STUDENT" ? getCourseCatalog() : getManagementCourses();
    const enrolled = role === "STUDENT" ? getCourses() : Promise.resolve([]);

    Promise.all([catalog, enrolled])
      .then(([catalogCourses, enrolledCourses]) => {
        if (!active) return;
        const course = [...catalogCourses,...enrolledCourses].find((c) => c.id === courseId);
        setAccess({
          title: course?.title,
          description: course?.description,
          isEnrolled: enrolledCourses.some((c) => c.id === courseId),
        });
      })
      .catch(() => {
        if (active) setAccess({ isEnrolled: false,error:"Could not verify course access. Try again when services are available." });
      });

    return () => {
      active = false;
    };
  }, [courseId,role,userId]);

  return access;
}
