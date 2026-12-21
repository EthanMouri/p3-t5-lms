/** @file Displays a course card and links to its ordered learning content. */
import { LuBookOpen, LuClock } from "react-icons/lu";
import { useNavigate } from "react-router";
import type { Course } from "../../types";
import { courseModulesPath } from "../../features/learningContent/learningContent";
import ClassAverageRating from "../Reviews/ClassAverageRating";
import "./CourseCard.css";

interface Props {
  course: Course;
}

const initials = (name: string) =>
  name
    .split(" ")
    .map((part) => part[0])
    .join("")
    .slice(0, 2)
    .toUpperCase();

const fmt = (date: Date) =>
  date.toLocaleDateString("en-US", {
    month: "short",
    day: "numeric",
    year: "numeric",
  });

/** Links to the shared course-content route; authorization is enforced separately. */
export default function CourseCard({ course }: Props) {
  const [from, to] = course.theme;
  const navigate = useNavigate();
  const contentPath = courseModulesPath(course.id);
  const goToContent = () => navigate(contentPath);

  return (
    <article
      className="course-card course-card--clickable"
      role="link"
      tabIndex={0}
      onClick={goToContent}
      onKeyDown={(event) => {
        if (event.key === "Enter" || event.key === " ") {
          event.preventDefault();
          goToContent();
        }
      }}
    >
      <div
        className="thumb"
        style={{ background: `linear-gradient(135deg, ${from}, ${to})` }}
      >
        <span className="thumb-letter">{course.title[0]}</span>
      </div>

      <div className="card-body">
        <span className="category" style={{ color: to }}>
          {course.category}
        </span>
        <h3 className="card-title">{course.title}</h3>
        <span
          className={`status ${course.isActive ? "is-active" : "is-inactive"}`}
        >
          {course.courseStatus === "DRAFT" ? "Draft" : course.courseStatus === "ARCHIVED" ? "Archived" : course.isActive ? "Active" : "Inactive"}
        </span>

        <div className="card-rating">
          <ClassAverageRating classId={course.id} />
        </div>

        <div className="meta">
          <span>
            <LuBookOpen />
            {course.lessons} lessons
          </span>
          <span>
            <LuClock /> {course.durationHours}h
          </span>
          <p className="dates">
            {fmt(course.startDate)} – {fmt(course.endDate)}
          </p>
        </div>

        <div className="card-row">
          <span className="avatar avatar-sm" style={{ background: to }}>
            {initials(course.instructor)}
          </span>
          <span>by {course.instructor}</span>
        </div>

      </div>
    </article>
  );
}
