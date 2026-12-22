import { useQuery } from "@tanstack/react-query";
import { Link, useParams } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { getProblemById, runCode } from "../api/problems";
import {
  createSubmission,
  getSubmission,
  getMySubmissions,
} from "../api/submissions";
import { ApiError } from "../api/http";
import { useAuth } from "../context/AuthContext";
import ProblemWorkspace from "../components/workspace/ProblemWorkspace";
import { SkeletonBlock } from "../components/ui/Skeleton";
import "../styles/pages/problems.css";
import "../styles/pages/problem-detail.css";
import "../styles/pages/submissions.css";

export default function ProblemDetailPage() {
  const { id } = useParams();
  const { t } = useTranslation();
  const { user, authLoading } = useAuth();
  const {
    data: problem,
    isPending,
    isError,
  } = useQuery({
    queryKey: ["problem", id],
    queryFn: ({ signal }) => {
      if (!id) {
        throw new Error("Missing problem ID");
      }

      return getProblemById(id, signal);
    },
    enabled: Boolean(id),
  });

  if (!id || isError) {
    return <p role="alert">{t("problemDetail.error")}</p>;
  }

  if (isPending || authLoading) {
    return <ProblemDetailSkeleton label={t("problemDetail.loading")} />;
  }

  const scope = `codeforge.draft/${user?.id ?? "guest"}/practice/${problem.id}/`;
  return (
    <section className="live-problem-detail">
      <Link className="back-link" to="/problems">
        ← {t("problemDetail.back")}
      </Link>
      <ProblemWorkspace
        key={scope}
        scope={scope}
        problem={problem}
        languages={["cpp", "java", "python"]}
        run={(request) => runCode(id, request)}
        submit={(body) => createSubmission({ ...body, problemId: problem.id })}
        detail={getSubmission}
        detailLink={(id) => "/submissions/" + id}
        history={
          user
            ? (page, signal) =>
                getMySubmissions(
                  { problemId: problem.id, page, size: 15 },
                  signal,
                )
            : undefined
        }
        error={(e) =>
          e instanceof ApiError && e.status === 401
            ? t("auth.loginRequired")
            : e.message
        }
      />
    </section>
  );
}

function ProblemDetailSkeleton({ label }: { label: string }) {
  return (
    <section
      className="problem-detail-skeleton"
      role="status"
      aria-label={label}
    >
      <div className="problem-detail-skeleton-panel">
        <SkeletonBlock className="skeleton--heading" />
        <SkeletonBlock className="skeleton--line skeleton--line-short" />
        <SkeletonBlock className="skeleton--line" />
        <SkeletonBlock className="skeleton--line" />
        <SkeletonBlock className="skeleton--line skeleton--line-short" />
        <div className="problem-detail-skeleton-samples">
          <SkeletonBlock className="skeleton--line skeleton--line-short" />
          <SkeletonBlock className="problem-detail-skeleton-sample" />
        </div>
      </div>
      <div className="problem-detail-skeleton-panel problem-detail-skeleton-editor">
        <div className="problem-detail-skeleton-editor-heading">
          <SkeletonBlock className="skeleton--line skeleton--line-short" />
          <SkeletonBlock className="skeleton--control" />
        </div>
        <SkeletonBlock className="problem-detail-skeleton-code" />
      </div>
    </section>
  );
}
