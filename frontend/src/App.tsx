/** @file Defines guest, signed-in, dashboard, and learning-content routes. */

import { Route, Routes } from "react-router";
import GuestRoute from "./components/Routes/GuestRoute";
import ProtectedRoute from "./components/Routes/ProtectedRoute";
import CourseManager from "./components/dashboards/Home";
import ReviewGrid from "./components/Reviews/ReviewGrid";
import WriteReview from "./components/Reviews/Write_Review";
import {
  ClassListPage,
  ClassSyllabusPage,
} from "./features/curriculum/ClassSyllabusPages";
// Course Paths — shelved until the scoped class specs are met; restore for the USP.
// import {
//   CreateCurriculumPage,
//   CurriculumDetailPage,
//   CurriculumListPage,
// } from "./features/curriculum/CurriculumPages";
import AssessmentsPage from "./features/assessments/AssessmentsPage";
import CourseDetailsPage from "./features/assessments/CourseDetailsPage";
import EnrollmentPage from "./features/assessments/EnrollmentPage";
import AssessmentDetailPage from "./features/assessments/AssessmentDetailPage";
import AssessmentPreviewPage from "./features/assessments/AssessmentPreviewPage";
import AssessmentAttemptPage from "./features/assessments/AssessmentAttemptPage";
import AssessmentEditorPage from "./features/assessments/AssessmentEditorPage";
import AssessmentRosterPage from "./features/assessments/AssessmentRosterPage";
import AdminPage from "./features/admin/AdminPage";
import About from "./pages/About";
import DashboardPage from "./pages/DashboardPage";
import LessonListPage from "./pages/LessonListPage";
import LessonEditorPage from "./pages/Lessons/LessonEditorPage";
import LessonPreviewPage from "./pages/Lessons/Temp_LessonPreviewPage";
import Temp_LessonEditorPage from "./pages/Lessons/Temp_LessonEditorPage";
import SavedLessonPage from "./pages/Lessons/SavedLessonPage";
import Login from "./pages/Login";
import ModuleDemoPage from "./pages/Modules/ModuleDemoPage";
import CourseModulesPage from "./pages/Modules/CourseModulesPage";
import NotifcationsPage from "./pages/NotificationsPage";
import Register from "./pages/Register";

function App() {
  return (
    <Routes>
      <Route element={<GuestRoute />}>
        <Route path="/" element={<About />} />
        <Route path="/login" element={<Login />} />
        <Route path="/register" element={<Register />} />
      </Route>

      <Route element={<ProtectedRoute />}>
        <Route path="/dashboard" element={<DashboardPage />}>
          <Route index element={<CourseManager />} />
          <Route path="enrollment" element={<EnrollmentPage />} />
          <Route path="enrollment/:courseId" element={<CourseDetailsPage />} />
          <Route path="assessments" element={<AssessmentsPage />} />
          <Route
            path="assessments/:assessmentId"
            element={<AssessmentDetailPage />}
          />
          <Route path="todo" element={<LessonListPage />} />
          <Route path="classes" element={<ClassListPage />} />
          <Route path="classes/:classId" element={<ClassSyllabusPage />} />
          <Route
            path="WriteReview"
            element={
              <>
                <WriteReview
                  userId={990003}
                  classId={991002}
                  className="Review Endpoint Same-Category Class"
                />
                <br />
                <ReviewGrid classId={991002} />
              </>
            }
          />
        </Route>

        <Route path="/dashboard/management" element={<AdminPage />} />

        <Route path="/notifications" element={<NotifcationsPage />} />

        <Route path="/lesson-preview" element={<LessonPreviewPage />} />
        <Route path="/lesson-editor-demo" element={<Temp_LessonEditorPage />} />
        <Route path="/module3-demo" element={<ModuleDemoPage />} />

        <Route path="/dashboard/assessments/:assessmentId/attempts/:attemptId" element={<AssessmentAttemptPage/>}/>
        <Route path="/dashboard/assessments/:assessmentId/students" element={<AssessmentRosterPage/>}/>
        <Route path="/dashboard/assessments/:assessmentId/preview" element={<AssessmentPreviewPage/>}/>
        <Route path="/dashboard/courses/:courseId/modules/:moduleId/assessments/new" element={<AssessmentEditorPage/>}/>
        <Route path="/dashboard/courses/:courseId/modules/:moduleId/assessments/:assessmentId/edit" element={<AssessmentEditorPage/>}/>
        <Route
          path="/dashboard/courses/:courseId/modules"
          element={<CourseModulesPage />}
        />
        <Route
          path="/dashboard/courses/:courseId/modules/:moduleId/lessons/new"
          element={<LessonEditorPage />}
        />
        <Route
          path="/dashboard/courses/:courseId/modules/:moduleId/lessons/:lessonId/edit"
          element={<LessonEditorPage />}
        />
        <Route
          path="/dashboard/courses/:courseId/lessons/:lessonId"
          element={<SavedLessonPage />}
        />
      </Route>
    </Routes>
  );
}

export default App;
