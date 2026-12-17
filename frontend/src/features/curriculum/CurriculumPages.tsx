import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import Button from '../../components/Button';
import { getCourseCatalog } from '../../services/courseService';
import type { Course, CourseCategory } from '../../types';
import {
  createCurriculum,
  getCurricula,
  getCurriculum,
  getCurriculumCourses,
} from './curriculumService';
import {
  curriculumCreatePath,
  curriculumDetailPath,
  curriculumPath,
  type Curriculum,
  type CurriculumLevel,
  type NewCurriculum,
} from './curriculum';
import './curriculum.css';

const LEVELS: CurriculumLevel[] = ['Beginner', 'Intermediate', 'Advanced'];
const CATEGORIES: CourseCategory[] = [
  'Design',
  'Development',
  'Data Science',
  'Cloud',
  'Business',
  'Marketing',
  'Security',
];

function LoadStatus({ error }: { error: string }) {
  return error ? <p role="alert">{error}</p> : <p role="status">Loading…</p>;
}

/** List of all curricula (programs). */
export function CurriculumListPage() {
  const [curricula, setCurricula] = useState<Curriculum[]>();
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    getCurricula()
      .then((value) => { if (active) setCurricula(value); })
      .catch((failure: Error) => { if (active) setError(failure.message); });
    return () => { active = false; };
  }, []);

  return (
    <section className="m4-page curriculum-page">
      <div className="curriculum-header">
        <div>
          <h1>Course Paths</h1>
          <p className="curriculum-subtitle">
            Structured programs that bundle courses into a guided learning path.
          </p>
        </div>
        <Link className="btn btn-dark" to={curriculumCreatePath}>+ New course path</Link>
      </div>

      {!curricula ? (
        <LoadStatus error={error} />
      ) : (
        <ul className="curriculum-grid">
          {curricula.map((curriculum) => {
            const [from, to] = curriculum.theme;
            return (
              <li key={curriculum.id}>
                <Link className="curriculum-card" to={curriculumDetailPath(curriculum.id)}>
                  <div
                    className="curriculum-thumb"
                    style={{ background: `linear-gradient(135deg, ${from}, ${to})` }}
                  >
                    <span className="curriculum-level">{curriculum.level}</span>
                  </div>
                  <div className="curriculum-card-body">
                    <span className="curriculum-category" style={{ color: to }}>
                      {curriculum.category}
                    </span>
                    <h2>{curriculum.title}</h2>
                    <p className="curriculum-desc">{curriculum.description}</p>
                    <span className="curriculum-count">{curriculum.courseIds.length} courses</span>
                  </div>
                </Link>
              </li>
            );
          })}
          {curricula.length === 0 && <li>No course paths yet — create the first one.</li>}
        </ul>
      )}
    </section>
  );
}

/** One curriculum: its description and the ordered courses it contains. */
export function CurriculumDetailPage() {
  const { curriculumId } = useParams();
  const [curriculum, setCurriculum] = useState<Curriculum>();
  const [courses, setCourses] = useState<Course[]>();
  const [error, setError] = useState('');
  const [notFound, setNotFound] = useState(false);

  useEffect(() => {
    let active = true;
    getCurriculum(Number(curriculumId))
      .then(async (found) => {
        if (!active) return;
        if (!found) { setNotFound(true); return; }
        setCurriculum(found);
        setCourses(await getCurriculumCourses(found));
      })
      .catch((failure: Error) => { if (active) setError(failure.message); });
    return () => { active = false; };
  }, [curriculumId]);

  if (notFound) {
    return (
      <section className="m4-page curriculum-page">
        <Link to={curriculumPath}>← Back to Course Paths</Link>
        <h1>Course path not found</h1>
      </section>
    );
  }

  return (
    <section className="m4-page curriculum-page">
      <Link to={curriculumPath}>← Back to Course Paths</Link>
      {!curriculum || !courses ? (
        <LoadStatus error={error} />
      ) : (
        <>
          <header className="curriculum-detail-head">
            <span className="curriculum-category" style={{ color: curriculum.theme[1] }}>
              {curriculum.category} · {curriculum.level}
            </span>
            <h1>{curriculum.title}</h1>
            <p>{curriculum.description}</p>
          </header>

          <h2 className="curriculum-section-title">
            Courses in this program ({courses.length})
          </h2>
          <ol className="curriculum-course-list">
            {courses.map((course, index) => (
              <li key={course.id} className="m4-card curriculum-course-row">
                <span className="curriculum-step" style={{ background: course.theme[1] }}>
                  {index + 1}
                </span>
                <div className="curriculum-course-info">
                  <h3>{course.title}</h3>
                  <p>{course.instructor} · {course.lessons} lessons · {course.durationHours}h</p>
                </div>
                <Link className="btn btn-outline" to={`/dashboard/enrollment/${course.id}`}>
                  Details
                </Link>
              </li>
            ))}
            {courses.length === 0 && <li>This course path has no courses yet.</li>}
          </ol>
        </>
      )}
    </section>
  );
}

/** Create a new curriculum: atoms (Input/Button) composed into a form. */
export function CreateCurriculumPage() {
  const navigate = useNavigate();
  const [courses, setCourses] = useState<Course[]>([]);
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [category, setCategory] = useState<CourseCategory>('Development');
  const [level, setLevel] = useState<CurriculumLevel>('Beginner');
  const [selected, setSelected] = useState<number[]>([]);
  const [errors, setErrors] = useState<{ title?: string; courses?: string }>({});
  const [submitting, setSubmitting] = useState(false);
  const [courseLoadError, setCourseLoadError] = useState('');

  useEffect(() => {
    let active = true;
    getCourseCatalog()
      .then((value) => { if (active) setCourses(value); })
      .catch((failure: Error) => {
        if (active) setCourseLoadError(failure.message);
      });
    return () => { active = false; };
  }, []);

  function toggleCourse(id: number) {
    setSelected((prev) =>
      prev.includes(id) ? prev.filter((value) => value !== id) : [...prev, id],
    );
  }

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault();
    const nextErrors: { title?: string; courses?: string } = {};
    if (!title.trim()) nextErrors.title = 'Give the course path a title.';
    if (selected.length === 0) nextErrors.courses = 'Pick at least one course.';
    setErrors(nextErrors);
    if (Object.keys(nextErrors).length > 0) return;

    setSubmitting(true);
    try {
      const input: NewCurriculum = {
        title: title.trim(),
        description: description.trim(),
        category,
        level,
        courseIds: selected,
      };
      const created = await createCurriculum(input);
      navigate(curriculumDetailPath(created.id));
    } catch (failure) {
      setErrors({ title: failure instanceof Error ? failure.message : 'Could not create course path.' });
      setSubmitting(false);
    }
  }

  return (
    <section className="m4-page curriculum-page">
      <Link to={curriculumPath}>← Back to Course Paths</Link>
      <h1>Create a course path</h1>

      <form className="curriculum-form" onSubmit={handleSubmit}>
        <div className="flex flex-col h-auto">
          <label htmlFor="title" className="text-sm">Title</label>
          <input
            id="title"
            name="title"
            type="text"
            className="rounded-md p-1 border-2 border-[#006494] py-1 bg-gray-50"
            value={title}
            onChange={(event) => setTitle(event.target.value)}
            placeholder="e.g. Full-Stack Developer Path"
          />
          {errors.title && <p className="text-xs text-red-500">{errors.title}</p>}
        </div>

        <div className="flex flex-col h-auto">
          <label htmlFor="description" className="text-sm">Description</label>
          <textarea
            id="description"
            name="description"
            className="rounded-md p-1 border-2 border-[#006494] py-1 bg-gray-50"
            rows={3}
            value={description}
            onChange={(event) => setDescription(event.target.value)}
            placeholder="What does this program prepare learners for?"
          />
        </div>

        <div className="curriculum-form-row">
          <label className="curriculum-field">
            <span className="text-sm">Category</span>
            <select value={category} onChange={(event) => setCategory(event.target.value as CourseCategory)}>
              {CATEGORIES.map((option) => <option key={option} value={option}>{option}</option>)}
            </select>
          </label>
          <label className="curriculum-field">
            <span className="text-sm">Level</span>
            <select value={level} onChange={(event) => setLevel(event.target.value as CurriculumLevel)}>
              {LEVELS.map((option) => <option key={option} value={option}>{option}</option>)}
            </select>
          </label>
        </div>

        <fieldset className="curriculum-picker">
          <legend className="text-sm">
            Courses{selected.length > 0 ? ` (${selected.length} selected)` : ''}
          </legend>
          {errors.courses && <p className="text-xs text-red-500">{errors.courses}</p>}
          {courseLoadError && <p role="alert">{courseLoadError}</p>}
          <div className="curriculum-picker-grid">
            {courses.map((course) => (
              <label
                key={course.id}
                className={`curriculum-pick${selected.includes(course.id) ? ' is-selected' : ''}`}
              >
                <input
                  type="checkbox"
                  checked={selected.includes(course.id)}
                  onChange={() => toggleCourse(course.id)}
                />
                <span>{course.title}</span>
              </label>
            ))}
          </div>
        </fieldset>

        <Button
          label={submitting ? 'Creating…' : 'Create course path'}
          type="submit"
          disabled={submitting}
        />
      </form>
    </section>
  );
}
