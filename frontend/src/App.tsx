import { lazy } from "react";
import {
  Navigate,
  Route,
  Routes,
  useLocation,
  useParams,
} from "react-router-dom";
import AppLayout from "./components/AppLayout";
import PasswordChangeGuard from "./components/PasswordChangeGuard";

const ContestsPage = lazy(() => import("./pages/ContestsPage"));
const ClassroomsPage = lazy(() => import("./pages/classrooms/ClassroomsPage"));
const ProblemList = lazy(() => import("./components/ProblemList"));
const ProblemDetailPage = lazy(() => import("./pages/ProblemDetailPage"));
const SubmissionDetailPage = lazy(() => import("./pages/SubmissionDetailPage"));
const LoginPage = lazy(() => import("./pages/LoginPage"));
const SubmissionHistoryPage = lazy(
  () => import("./pages/SubmissionHistoryPage"),
);
const RegisterPage = lazy(() => import("./pages/RegisterPage"));
const ProfilePage = lazy(() => import("./pages/ProfilePage"));
const AdminRoute = lazy(() => import("./components/admin/AdminRoute"));
const AdminProblemsPage = lazy(() => import("./pages/admin/AdminProblemsPage"));
const AdminUsersPage = lazy(() => import("./pages/admin/AdminUsersPage"));
const AdminProblemFormPage = lazy(
  () => import("./pages/admin/AdminProblemFormPage"),
);
function AdminTestCasesRedirect() {
  const { id = "" } = useParams();
  const { search } = useLocation();
  const next = new URLSearchParams(search);
  next.set("tab", "test-cases");
  return (
    <Navigate
      to={`/admin/problems/${encodeURIComponent(id)}?${next}`}
      replace
    />
  );
}

export default function App() {
  return (
    <Routes>
      <Route element={<AppLayout />}>
        <Route element={<PasswordChangeGuard />}>
          <Route index element={<Navigate to="/problems" replace />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/profile" element={<ProfilePage own />} />
          <Route path="/users/:id" element={<ProfilePage />} />
          <Route
            path="/classrooms/:roomId?/:assignmentId?"
            element={<ClassroomsPage />}
          />
          <Route
            path="/contests/:contestId?/:problemId?"
            element={<ContestsPage />}
          />
          <Route path="/problems" element={<ProblemList />} />
          <Route path="/problems/:id" element={<ProblemDetailPage />} />
          <Route path="/submissions/:id" element={<SubmissionDetailPage />} />
          <Route path="/submissions" element={<SubmissionHistoryPage />} />
          <Route element={<AdminRoute />}>
            <Route path="/admin/problems" element={<AdminProblemsPage />} />
            <Route path="/admin/users" element={<AdminUsersPage />} />
            <Route
              path="/admin/problems/new"
              element={<AdminProblemFormPage create />}
            />
            <Route
              path="/admin/problems/:id"
              element={<AdminProblemFormPage />}
            />
            <Route
              path="/admin/problems/:id/test-cases"
              element={<AdminTestCasesRedirect />}
            />
          </Route>
        </Route>
      </Route>
    </Routes>
  );
}
