/** @file Provides a direct link to the shared course-content route. */
import { Link } from "react-router";
import { courseModulesPath } from "../../features/learningContent/learningContent";
import "../../styles/Modules/CourseModules.css";

/** Opens course content using the role of the currently signed-in user. */
export default function ModuleDemoPage() {
  return (
    <main className="learning-page">
      <div className="learning-container">
        <h1>Learning content demo</h1>
        <div className="learning-demo-links">
          <Link className="learning-button" to={courseModulesPath(8)}>
            Open course 8
          </Link>
        </div>
      </div>
    </main>
  );
}
