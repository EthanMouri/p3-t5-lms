import { useEffect, useState } from 'react';
import LessonList from '../components/LessonList/LessonList';
import type { LessonListItem } from '../components/LessonList/LessonList';
import { courseAPIService, type CourseApiResponse } from '../api/CourseAPIService';
import { getPublishedCourseModules } from '../api/lessonContentApi';
import type { CourseModulesResponse } from '../interfaces/Modules/CourseModulesResponse';
import { assessmentPath } from '../features/assessments/assessment';
import { lessonViewPath } from '../features/learningContent/learningContent';
import { useAuth } from '../hooks/useAuth';
import { getLearningContentErrorMessage } from '../utils/getLearningContentErrorMessage';

type ModuleItemWithCreationDate =
  CourseModulesResponse['modules'][number]['items'][number] & {
    createdAt?: string | null;
  };
type ModuleWithCreationDates = Omit<
  CourseModulesResponse['modules'][number],
  'items'
> & { items: ModuleItemWithCreationDate[] };
type CourseModulesWithCreationDates = Omit<CourseModulesResponse, 'modules'> & {
  modules: ModuleWithCreationDates[];
};

function mapCourseModules(
  courses: CourseApiResponse[],
  courseModules: CourseModulesWithCreationDates[],
): LessonListItem[] {
  return courseModules.flatMap((response, index) => {
    const course = courses[index];
    const completedLessons = new Set(response.completedLessonIds ?? []);

    return response.modules.flatMap((module) =>
      module.items.flatMap<LessonListItem>((item) => {
        if (item.kind === 'lesson') {
          if (!item.lessonId) return [];
          return [{
            id: item.lessonId,
            type: 'lesson',
            name: item.title,
            Class: response.courseTitle,
            lessonRoute: lessonViewPath(response.courseId, item.lessonId),
            dueDate: null,
            createdAt: item.createdAt ?? null,
            totalPoints: null,
            isArchived: !course.isActive,
            isCompleted: completedLessons.has(item.lessonId),
          }];
        }

        if (item.assessmentId === null) return [];
        const assessment = response.assessments?.[item.assessmentId];

        return [{
          id: `assessment:${item.assessmentId}`,
          type: 'assignment',
          name: assessment?.title ?? item.title,
          Class: response.courseTitle,
          lessonRoute: assessmentPath(item.assessmentId),
          dueDate: assessment?.dueAt || null,
          totalPoints: assessment?.latestScore?.totalPoints ?? assessment?.questionCount ?? null,
          earnedPoints: assessment?.latestScore?.earnedPoints ?? null,
          isArchived: !course.isActive || Boolean(assessment?.archived),
          isCompleted: Boolean(assessment?.completed || assessment?.latestScore),
        }];
      }),
    );
  });
}

export default function LessonListPage() {
  const { user, loading: authLoading } = useAuth();
  const userId = user?.userId;
  const role = user?.role;
  const [result, setResult] = useState<{
    key: string;
    items: LessonListItem[];
    currentTime: number;
    error: string;
  }>();
  const requestKey = `${userId ?? ''}:${role ?? ''}`;
  const currentResult = result?.key === requestKey ? result : undefined;
  const loading = authLoading || (!!userId && !!role && !currentResult);

  useEffect(() => {
    if (authLoading || !userId || !role) return;

    const controller = new AbortController();
    const key = `${userId}:${role}`;

    async function loadLessons() {
      try {
        const courses =
          role === 'STUDENT'
            ? await courseAPIService.getEnrolledCourses()
            : await courseAPIService.getTeachingCourses();
        const readable=courses.filter(course=>course.courseStatus!=="ARCHIVED" && course.courseStatus!=="DRAFT");
        const results=await Promise.allSettled(readable.map(course=>getPublishedCourseModules(course.id,controller.signal)));
        const pairs=results.flatMap((result,index)=>result.status==="fulfilled"?[{course:readable[index],modules:result.value}]:[]);

        if (!controller.signal.aborted) {
          setResult({
            key,
            items: mapCourseModules(pairs.map(pair=>pair.course),pairs.map(pair=>pair.modules)),
            currentTime: Date.now(),
            error: results.some(result=>result.status==='rejected') ? 'Some courses could not be loaded. Showing available lessons.' : '',
          });
        }
      } catch (requestError) {
        if (!controller.signal.aborted) {
          setResult({
            key,
            items: [],
            currentTime: Date.now(),
            error: getLearningContentErrorMessage(requestError),
          });
        }
      }
    }

    void loadLessons();
    return () => controller.abort();
  }, [authLoading, role, userId]);

  if (!authLoading && (!userId || !role)) {
    return (
      <main style={{ minHeight: '100vh', padding: '32px 24px', background: '#f4f4f8' }}>
        <p role="alert">Sign in to view your lessons.</p>
      </main>
    );
  }

  return (
    <main style={{ minHeight: '100vh', padding: '32px 24px', background: '#f4f4f8' }}>
      {authLoading || loading ? (
        <p role="status">Loading lessons…</p>
      ) : (
        <>
        {currentResult?.error && <p role="alert">{currentResult.error}</p>}
        <LessonList
          items={currentResult?.items ?? []}
          currentTime={currentResult?.currentTime ?? 0}
          isStudent={role === 'STUDENT'}
        />
        </>
      )}
    </main>
  );
}
