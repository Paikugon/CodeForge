import { useQuery } from "@tanstack/react-query";
import { Link, useLocation, useSearchParams } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { FileClock, RefreshCw } from "lucide-react";
import { getMySubmissions, getSubmissions } from "../api/submissions";
import { ApiError } from "../api/http";
import { useAuth } from "../context/AuthContext";
import { SkeletonTable } from "../components/ui/Skeleton";
import type { SubmissionVerdict } from "../types/submission";
import {
  HistoryTable,
  Filters,
  size,
  verdicts,
  parseProblemId,
} from "../components/SubmissionHistory";
export default function SubmissionHistoryPage() {
  const { t } = useTranslation("submissionHistory");
  const { hasToken, user } = useAuth();
  const location = useLocation();
  const [search, setSearch] = useSearchParams();
  const mine = search.get("scope") === "mine";
  const rawPage = Number(search.get("page") ?? "0");
  const page =
    Number.isSafeInteger(rawPage) && rawPage >= 0 && rawPage <= 1_000_000
      ? rawPage
      : 0;
  const problemId = parseProblemId(search.get("problemId") ?? "");
  const rawVerdict = search.get("verdict") as SubmissionVerdict | null;
  const verdict =
    mine && rawVerdict && verdicts.includes(rawVerdict)
      ? rawVerdict
      : undefined;
  const needsLogin = mine && !hasToken;
  const query = useQuery({
    queryKey: [
      "submission-history",
      {
        scope: mine ? "mine" : "all",
        userId: mine ? user?.id : undefined,
        page,
        problemId,
        verdict,
      },
    ],
    queryFn: ({ signal }) =>
      (mine ? getMySubmissions : getSubmissions)(
        { page, size, sort: "createdAt,desc", problemId, verdict },
        signal,
      ),
    enabled: !needsLogin,
    staleTime: 15_000,
    retry: false,
    refetchOnWindowFocus: false,
  });

  function applyFilters(id?: number, result?: SubmissionVerdict) {
    const next = new URLSearchParams();
    if (mine) next.set("scope", "mine");
    if (id) next.set("problemId", String(id));
    if (mine && result) next.set("verdict", result);
    setSearch(next);
  }

  function tabUrl(own: boolean) {
    const next = new URLSearchParams();
    if (own) next.set("scope", "mine");
    if (problemId) next.set("problemId", String(problemId));
    return `/submissions${next.size ? `?${next}` : ""}`;
  }

  const data = query.data;
  const authenticationError =
    query.error instanceof ApiError && query.error.status === 401;
  const forbidden =
    query.error instanceof ApiError && query.error.status === 403;
  const returnTo = location.pathname + location.search;

  return (
    <section
      className="live-submission-history"
      aria-labelledby="history-title"
    >
      <div className="history-heading">
        <div>
          <h1 id="history-title">{t("title")}</h1>
          <p>{t("description")}</p>
        </div>
        <button
          type="button"
          className="button"
          disabled={query.isFetching || needsLogin}
          onClick={() => void query.refetch()}
        >
          <RefreshCw
            size={15}
            className={query.isFetching ? "spin" : undefined}
            aria-hidden="true"
          />
          {t("refresh")}
        </button>
      </div>

      <nav className="history-tabs" aria-label={t("title")}>
        <Link to={tabUrl(false)} aria-current={!mine ? "page" : undefined}>
          {t("all")}
        </Link>
        <Link to={tabUrl(true)} aria-current={mine ? "page" : undefined}>
          {t("mine")}
        </Link>
      </nav>

      {needsLogin || authenticationError ? (
        <div className="history-state">
          <FileClock size={32} aria-hidden="true" />
          <h2>{t("loginTitle")}</h2>
          <p>{t("loginDescription")}</p>
          <Link
            to="/login"
            state={{ from: returnTo }}
            className="button primary"
          >
            {t("login")}
          </Link>
        </div>
      ) : (
        <>
          <Filters
            key={`${mine}:${problemId}:${verdict}`}
            problemId={problemId}
            verdict={verdict}
            mine={mine}
            onApply={applyFilters}
          />
          {!mine && <p className="history-filter-note">{t("allFilterNote")}</p>}
          {query.isError && (
            <div className="history-error" role="alert">
              <span>
                {t(
                  forbidden ? "forbidden" : data ? "updateError" : "loadError",
                )}
              </span>
              {!forbidden && (
                <button
                  type="button"
                  className="button"
                  disabled={query.isFetching}
                  onClick={() => void query.refetch()}
                >
                  {t("retry")}
                </button>
              )}
            </div>
          )}
          {query.isPending ? (
            <SkeletonTable columns={7} rows={6} label={t("loading")} />
          ) : (
            data &&
            !forbidden && (
              <HistoryTable
                key={search.toString()}
                batch={!mine && user?.role === "ADMIN" ? { path: "/submissions", problemId } : undefined}
                data={data}
                page={page}
                fetching={query.isFetching}
                filtered={!!(problemId || verdict)}
                onPageChange={(value) => {
                  const next = new URLSearchParams(search);
                  if (value) next.set("page", String(value));
                  else next.delete("page");
                  setSearch(next);
                }}
              />
            )
          )}
        </>
      )}
    </section>
  );
}
