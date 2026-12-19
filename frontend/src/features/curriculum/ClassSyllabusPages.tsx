import { useEffect, useState } from "react";
import { Link, useParams } from "react-router";
import ReviewGrid from "../../components/Reviews/ReviewGrid";
import WriteReview from "../../components/Reviews/Write_Review";
import { getCurrentUser } from "../../currentUser";
import { getCourseCatalog } from "../../services/courseService";
import type { Course } from "../../types";
import { courseModulesPath } from "../../features/learningContent/learningContent";
import { getClassSyllabus } from "./classSyllabusService";
import {
  classesPath,
  type ClassSyllabus,
} from "./classSyllabus";
import "./classSyllabus.css";

function LoadStatus({ error }: { error: string }) {
  return error ? <p role="alert">{error}</p> : <p role="status">Loading…</p>;
}

/** Lists classes (= courses); each links to its syllabus. */
export function ClassListPage() {
  const [classes, setClasses] = useState<Course[]>();
  const [error, setError] = useState("");

  useEffect(() => {
    let active = true;
    getCourseCatalog()
      .then((value) => {
        if (active) setClasses(value);
      })
      .catch((failure: Error) => {
        if (active) setError(failure.message);
      });
    return () => {
      active = false;
    };
  }, []);

  return (
    <section className="m4-page syllabus-page">
      <header className="syllabus-list-head">
        <h1>Classes</h1>
        <p className="syllabus-subtitle">
          Pick a class to see its syllabus — lessons, assessments, and student
          reviews.
        </p>
      </header>

      {!classes ? (
        <LoadStatus error={error} />
      ) : (
        <ul className="syllabus-class-grid">
          {classes.map((cls) => (
            <li key={cls.id}>
              <Link
                className="syllabus-class-card"
                to={courseModulesPath(cls.id)}
              >
                <span
                  className="syllabus-class-cat"
                  style={{ color: cls.theme[1] }}
                >
                  {cls.category}
                </span>
                <h2>{cls.title}</h2>
                <p>
                  {cls.instructor} · {cls.lessons} lessons · {cls.durationHours}
                  h
                </p>
              </Link>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}

/**
 * The four audiences a class page serves. Until Module 1 (auth) and real
 * enrollment are wired, a preview toggle stands in for the viewer's role +
 * enrollment so every audience view is demoable; swap `viewer` for real data later.
 */
type ViewerState =
  | "student-unenrolled"
  | "student-enrolled"
  | "teacher-owner"
  | "teacher-other";

const VIEWER_OPTIONS: ReadonlyArray<{ value: ViewerState; label: string }> = [
  { value: "student-unenrolled", label: "Student · not enrolled" },
  { value: "student-enrolled", label: "Student · enrolled" },
  { value: "teacher-owner", label: "Teacher/Admin · this class" },
  { value: "teacher-other", label: "Teacher · other class" },
];

/** One class: its syllabus (lessons + assessments) and its student reviews. */
export function ClassSyllabusPage() {
  const { classId } = useParams();
  const id = Number(classId);

  return <ClassSyllabusContent key={id} id={id} />;
}

/** Keeps each class's loaded data and page controls in separate React state. */
function ClassSyllabusContent({ id }: { id: number }) {
  const [course, setCourse] = useState<Course>();
  const [syllabus, setSyllabus] = useState<ClassSyllabus>();
  const [error, setError] = useState("");
  const [notFound, setNotFound] = useState(false);

  const [viewer, setViewer] = useState<ViewerState>("student-unenrolled");
  const [enrollMessage, setEnrollMessage] = useState("");
  const [writingReview, setWritingReview] = useState(false);

  useEffect(() => {
    let active = true;
    getCourseCatalog()
      .then((allCourses) => {
        if (!active) return;
        const match = allCourses.find((c) => c.id === id);
        if (!match) {
          setNotFound(true);
          return;
        }
        setCourse(match);
        setSyllabus(getClassSyllabus(match));
      })
      .catch((failure: Error) => {
        if (active) setError(failure.message);
      });
    return () => {
      active = false;
    };
  }, [id]);

  function selectViewer(next: ViewerState) {
    setViewer(next);
    setEnrollMessage("");
    setWritingReview(false);
  }

  if (notFound) {
    return (
      <section className="m4-page syllabus-page">
        <Link to={classesPath}>← Back to Classes</Link>
        <h1>Class not found</h1>
      </section>
    );
  }

  return (
    <section className="m4-page syllabus-page">
      <Link to={classesPath}>← Back to Classes</Link>

      <div
        className="syllabus-preview-bar"
        role="group"
        aria-label="Preview this page as a different viewer"
      >
        <span className="syllabus-preview-label">Preview as</span>
        {VIEWER_OPTIONS.map((opt) => (
          <button
            key={opt.value}
            type="button"
            className={`syllabus-preview-btn${viewer === opt.value ? " is-active" : ""}`}
            aria-pressed={viewer === opt.value}
            onClick={() => selectViewer(opt.value)}
          >
            {opt.label}
          </button>
        ))}
      </div>

      {!course || !syllabus ? (
        <LoadStatus error={error} />
      ) : (
        <>
          <header className="syllabus-head">
            <div>
              <span
                className="syllabus-class-cat"
                style={{ color: course.theme[1] }}
              >
                {course.category} · {course.instructor}
              </span>
              <h1>{course.title}</h1>
              <p>{course.description}</p>
            </div>
            <div className="syllabus-head-actions">
              {viewer === "student-unenrolled" && (
                <button
                  type="button"
                  className="btn btn-dark"
                  onClick={() => {
                    selectViewer("student-enrolled");
                    setEnrollMessage(`You are enrolled in ${course.title}.`);
                  }}
                >
                  Enroll in class
                </button>
              )}
              {viewer === "student-enrolled" && (
                <span className="syllabus-pill is-enrolled">✓ Enrolled</span>
              )}
              {viewer === "teacher-owner" && (
                <span className="syllabus-pill is-owner">
                  You teach this class
                </span>
              )}
              {viewer === "teacher-other" && (
                <span className="syllabus-pill is-muted">
                  Viewing as faculty
                </span>
              )}
              {enrollMessage && (
                <p role="status" className="syllabus-enroll-msg">
                  {enrollMessage}
                </p>
              )}
            </div>
          </header>

          {viewer === "teacher-owner" && (
            <div className="syllabus-manage">
              <span className="syllabus-manage-label">Instructor tools</span>
              <button type="button" className="btn btn-outline">
                Edit syllabus
              </button>
              <button type="button" className="btn btn-outline">
                Add assessment
              </button>
              <button type="button" className="btn btn-outline">
                Manage roster
              </button>
              <span className="syllabus-note">wired in Sprint 2</span>
            </div>
          )}

          <div className="syllabus-cols">
            <section className="syllabus-col">
              <h2 className="syllabus-section-title">
                Lessons{" "}
                <span className="syllabus-badge">{syllabus.lessonCount}</span>
              </h2>
              {syllabus.lessonCount > syllabus.lessons.length && (
                <p className="syllabus-note">
                  Showing the first {syllabus.lessons.length} of{" "}
                  {syllabus.lessonCount}.
                </p>
              )}
              <ol className="syllabus-rows">
                {syllabus.lessons.map((lesson) => (
                  <li key={lesson.id} className="m4-card syllabus-row">
                    <span
                      className="syllabus-step"
                      style={{ background: course.theme[1] }}
                    >
                      {lesson.id}
                    </span>
                    <span className="syllabus-row-title">{lesson.title}</span>
                    <span className="syllabus-row-meta">
                      {lesson.durationMinutes} min
                    </span>
                  </li>
                ))}
              </ol>
            </section>

            <section className="syllabus-col">
              <h2 className="syllabus-section-title">
                Assessments{" "}
                <span className="syllabus-badge">
                  {syllabus.totalPoints} pts
                </span>
              </h2>
              <ul className="syllabus-rows">
                {syllabus.assessments.map((a) => (
                  <li key={a.id} className="m4-card syllabus-row">
                    <span
                      className={`syllabus-tag tag-${a.type.toLowerCase()}`}
                    >
                      {a.type}
                    </span>
                    <span className="syllabus-row-title">{a.title}</span>
                    <span className="syllabus-row-meta">
                      {a.points} pts · due day {a.dueOffsetDays}
                    </span>
                  </li>
                ))}
              </ul>
            </section>
          </div>

          <section className="syllabus-reviews">
            <h2 className="syllabus-section-title">Student Reviews</h2>
            {viewer === "student-enrolled" && (
              <div className="syllabus-review-write">
                {writingReview ? (
                  <WriteReview
                    userId={getCurrentUser("student").id}
                    classId={id}
                    className={course.title}
                    instructorName={course.instructor}
                  />
                ) : (
                  <button
                    type="button"
                    className="btn btn-outline"
                    onClick={() => setWritingReview(true)}
                  >
                    Write a review
                  </button>
                )}
              </div>
            )}
            <ReviewGrid classId={id} />
          </section>
        </>
      )}
    </section>
  );
}
