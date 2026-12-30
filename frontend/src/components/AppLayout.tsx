import { Suspense, useEffect, useState } from "react";
import {
  Link,
  NavLink,
  Outlet,
  useLocation,
  useNavigate,
} from "react-router-dom";
import {
  ChevronRight,
  Code2,
  GraduationCap,
  Trophy,
  FileClock,
  Menu,
  Moon,
  Sun,
  UserRound,
  Settings2,
  UsersRound,
} from "lucide-react";
import LanguageSwitcher from "./LanguageSwitcher";
import { useTheme } from "../context/ThemeContext";
import { useTranslation } from "react-i18next";
import { useAuth } from "../context/AuthContext";
import { getSkeletonPageForLocation, PageSkeleton } from "./ui/Skeleton";

export default function AppLayout() {
  const { pathname, search, hash } = useLocation();
  const [menuOpen, setMenuOpen] = useState(false);

  const { theme, toggleTheme } = useTheme();

  const { t, i18n } = useTranslation();

  const { hasToken, user, signOut, usersForbidden } = useAuth();
  const navigate = useNavigate();

  useEffect(() => {
    document.documentElement.dataset.theme = theme;

    try {
      localStorage.setItem("codeforge-theme", theme);
    } catch {
      // Theme vẫn hoạt động khi browser không cho lưu.
    }
  }, [theme]);

  useEffect(() => {
    setMenuOpen(false);
  }, [pathname]);

  useEffect(() => {
    if (!menuOpen) return;

    const closeOnEscape = (event: KeyboardEvent) => {
      if (event.key === "Escape") setMenuOpen(false);
    };

    window.addEventListener("keydown", closeOnEscape);
    return () => window.removeEventListener("keydown", closeOnEscape);
  }, [menuOpen]);

  const problemManagementTitle = ["ADMIN", "PROBLEM_MANAGER"].includes(
    user?.role ?? "",
  )
    ? t("admin:title")
    : t("admin:authoredProblems");

  return (
    <div className="app-shell">
      <aside
        id="main-navigation"
        className={`sidebar ${menuOpen ? "open" : ""}`}
      >
        <Link
          to="/problems"
          className="brand"
          onClick={() => setMenuOpen(false)}
        >
          <span className="brand-icon">
            <Code2 size={24} />
          </span>
          <span>
            CodeForge<span className="brand-dot">.</span>
          </span>
        </Link>

        <div className="workspace-label">YOUR WORKSPACE</div>

        <nav aria-label="Main navigation">
          <NavLink
            to="/problems"
            className={({ isActive }) => `nav-item ${isActive ? "active" : ""}`}
            onClick={() => setMenuOpen(false)}
          >
            <Code2 size={19} />
            Practice
          </NavLink>
          <NavLink
            to="/contests"
            onClick={() => setMenuOpen(false)}
            className={({ isActive }) => `nav-item ${isActive ? "active" : ""}`}
          >
            <Trophy size={19} />
            {t("contest:title")}
          </NavLink>
          <NavLink
            to="/classrooms"
            onClick={() => setMenuOpen(false)}
            className={({ isActive }) => `nav-item ${isActive ? "active" : ""}`}
          >
            <GraduationCap size={19} />
            {i18n.language === "vi" ? "Lớp học" : "Classrooms"}
          </NavLink>
          <NavLink
            to="/submissions"
            className={({ isActive }) => `nav-item ${isActive ? "active" : ""}`}
            onClick={() => setMenuOpen(false)}
          >
            <FileClock size={19} />
            {t("submissionHistory:title")}
          </NavLink>
          <NavLink
            to="/profile"
            className={({ isActive }) => `nav-item ${isActive ? "active" : ""}`}
            onClick={() => setMenuOpen(false)}
          >
            <UserRound size={19} />
            {t("profile:mine")}
          </NavLink>
          {user && !user.mustChangePassword && (
            <>
              <NavLink
                to="/admin/problems"
                className={({ isActive }) =>
                  `nav-item ${isActive ? "active" : ""}`
                }
                onClick={() => setMenuOpen(false)}
              >
                <Settings2 size={19} />
                {problemManagementTitle}
              </NavLink>
              {!usersForbidden && user?.role === "ADMIN" && (
                <NavLink
                  to="/admin/users"
                  className={({ isActive }) =>
                    `nav-item ${isActive ? "active" : ""}`
                  }
                  onClick={() => setMenuOpen(false)}
                >
                  <UsersRound size={19} />
                  {t("adminUsers:title")}
                </NavLink>
              )}
            </>
          )}
        </nav>

        <div className="sidebar-bottom">
          <span className="sidebar-caption">HUTECH CAPSTONE · 2026</span>
        </div>
      </aside>

      {menuOpen && (
        <button
          type="button"
          className="mobile-backdrop"
          aria-label="Close navigation"
          onClick={() => setMenuOpen(false)}
        />
      )}

      <div className="main-shell">
        <header className="topbar">
          <div className="breadcrumb">
            <button
              type="button"
              className="icon-button mobile-menu"
              aria-label="Open navigation"
              aria-controls="main-navigation"
              aria-expanded={menuOpen}
              onClick={() => setMenuOpen((open) => !open)}
            >
              <Menu size={20} />
            </button>

            <span className="breadcrumb-root">Workspace</span>
            <ChevronRight size={14} />
            <strong>
              {pathname.startsWith("/contests")
                ? t("contest:title")
                : pathname.startsWith("/classrooms")
                  ? i18n.language === "vi"
                    ? "Lớp học"
                    : "Classrooms"
                  : pathname.startsWith("/admin/")
                    ? problemManagementTitle
                    : pathname.startsWith("/profile") ||
                        pathname.startsWith("/users/")
                      ? t("profile:title")
                      : pathname === "/register"
                        ? t("account:register")
                        : pathname === "/login"
                          ? t("auth.login")
                          : pathname.startsWith("/submissions")
                            ? t("submissionHistory:title")
                            : pathname.startsWith("/problems/")
                              ? "Problem"
                              : "Practice"}
            </strong>
          </div>

          <div className="header-actions">
            {hasToken && !pathname.startsWith("/classrooms") && (
              <Link
                to="/classrooms"
                className="icon-button classroom-shortcut"
                aria-label={t("classroom:common.classrooms")}
                title={t("classroom:common.classrooms")}
              >
                <GraduationCap size={19} />
              </Link>
            )}
            <button
              type="button"
              className="icon-button theme-toggle"
              aria-label={`Switch to ${theme === "light" ? "dark" : "light"} mode`}
              onClick={() => toggleTheme()}
            >
              {theme === "light" ? <Moon size={18} /> : <Sun size={18} />}
            </button>

            <div className="live-language">
              <LanguageSwitcher />
            </div>

            {hasToken ? (
              <div className="header-account">
                <Link
                  to="/profile"
                  className="header-profile-link"
                  title={user?.username}
                >
                  {user?.displayName?.trim() ||
                    user?.username ||
                    t("auth.account")}
                </Link>

                <button
                  type="button"
                  className="button"
                  onClick={() => {
                    signOut();
                    navigate("/problems", { replace: true });
                  }}
                >
                  {t("auth.logout")}
                </button>
              </div>
            ) : (
              <Link
                to="/login"
                state={{ from: pathname + search + hash }}
                className="button"
              >
                {t("auth.login")}
              </Link>
            )}
          </div>
        </header>

        <main className="main-content">
          <Suspense
            fallback={
              <PageSkeleton
                page={getSkeletonPageForLocation(pathname, search)}
                label={t("app.loading")}
              />
            }
          >
            <Outlet />
          </Suspense>
        </main>

        <footer className="footer">
          <span>CodeForge / Practice. Solve. Grow.</span>
          <span>Forged through practice.</span>
        </footer>
      </div>
    </div>
  );
}
