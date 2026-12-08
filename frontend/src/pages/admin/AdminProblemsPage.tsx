import { useEffect, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useSearchParams } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { Plus, RefreshCw } from "lucide-react";
import {
  deleteProblem,
  getAuthoredProblems,
  getProblems,
} from "../../api/problems";
import { useAuth } from "../../context/AuthContext";
import Table from "../../components/ui/Table";
import { SkeletonTable } from "../../components/ui/Skeleton";
import {
  AdminError,
  AdminPagination,
  ConfirmDialog,
} from "../../components/admin/AdminUi";
import { problemStatuses, type Problem } from "../../types/problem";

export default function AdminProblemsPage() {
  const { t } = useTranslation("admin");
  const client = useQueryClient();
  const [search, setSearch] = useSearchParams();
  const rawPage = Number(search.get("page") ?? 0);
  const page =
    Number.isSafeInteger(rawPage) && rawPage >= 0 && rawPage <= 1_000_000
      ? rawPage
      : 0;
  const difficultyValue = search.get("difficulty");
  const difficulty = ["EASY", "MEDIUM", "HARD"].includes(difficultyValue ?? "")
    ? (difficultyValue as Problem["difficulty"])
    : undefined;
  const status = problemStatuses.find(
    (value) => value === search.get("status"),
  );
  const { user } = useAuth();
  const canManage = user?.role === "ADMIN" || user?.role === "PROBLEM_MANAGER";
  const authored = !canManage || search.get("scope") === "authored";
  const title = authored ? t("authoredProblems") : t("title");
  const [deleting, setDeleting] = useState<Problem | null>(null);
  const [saved, setSaved] = useState(false);
  const query = useQuery({
    queryKey: ["admin", "problems", { page, difficulty, status, authored }],
    queryFn: ({ signal }) =>
      (authored ? getAuthoredProblems : getProblems)(
        { page, size: 20, difficulty, status },
        signal,
      ),
    retry: false,
    staleTime: 30_000,
    refetchOnWindowFocus: false,
  });
  useEffect(() => {
    if (!saved) {
      return;
    }

    const timeout = window.setTimeout(() => setSaved(false), 5_000);
    return () => window.clearTimeout(timeout);
  }, [saved]);
  const refresh = async () => {
    await Promise.all([
      client.invalidateQueries({ queryKey: ["admin"] }),
      client.invalidateQueries({ queryKey: ["problems"] }),
      client.invalidateQueries({ queryKey: ["problem"] }),
      client.invalidateQueries({ queryKey: ["profile"] }),
    ]);
  };
  const remove = useMutation({
    mutationFn: deleteProblem,
    retry: false,
    onSuccess: async () => {
      setDeleting(null);
      setSaved(true);
      await refresh();
    },
  });
  const pending = remove.isPending;
  const rows = query.data?.content ?? [];

  return (
    <section className="live-admin" aria-labelledby="admin-title">
      <div className="admin-heading">
        <h1 id="admin-title">{title}</h1>
        <div className="admin-actions">
          {canManage && (
            <Link to="/admin/problems?status=PENDING_REVIEW" className="button">
              {t("review.queue")}
            </Link>
          )}
          <button
            className="button"
            type="button"
            disabled={pending || query.isFetching}
            onClick={() => void query.refetch()}
          >
            <RefreshCw size={15} />
            {t("refresh")}
          </button>
          <Link to="/admin/problems/new" className="button primary">
            <Plus size={16} />
            {t("newProblem")}
          </Link>
        </div>
      </div>
      <form
        key={`${difficulty}:${status}:${authored}`}
        className="admin-filters"
        onSubmit={(event) => {
          event.preventDefault();
          const values = new FormData(event.currentTarget);
          const next = new URLSearchParams();
          for (const key of ["difficulty", "status", "scope"]) {
            const value = String(values.get(key) ?? "");
            if (value) next.set(key, value);
          }
          setSearch(next);
        }}
      >
        <label>
          {t("difficulty")}
          <select name="difficulty" defaultValue={difficulty ?? ""}>
            <option value="">{t("all")}</option>
            {["EASY", "MEDIUM", "HARD"].map((value) => (
              <option key={value} value={value}>
                {t(value.toLowerCase())}
              </option>
            ))}
          </select>
        </label>
        {canManage && (
          <label>
            {t("problemScope")}
            <select name="scope" defaultValue={authored ? "authored" : ""}>
              <option value="">{t("allProblems")}</option>
              <option value="authored">{t("authoredProblems")}</option>
            </select>
          </label>
        )}
        <label>
          {t("problemStatus")}
          <select name="status" defaultValue={status ?? ""}>
            <option value="">{t("all")}</option>
            {problemStatuses.map((value) => (
              <option key={value} value={value}>
                {t(`statuses.${value}`)}
              </option>
            ))}
          </select>
        </label>
        <button className="button primary" type="submit" disabled={pending}>
          {t("apply")}
        </button>
      </form>
      {saved && (
        <div className="toast" role="status" aria-live="polite">
          {t("saved")}
        </div>
      )}
      {query.isError && (
        <AdminError error={query.error} retry={() => void query.refetch()} />
      )}
      {remove.isError && !deleting && <AdminError error={remove.error} />}
      {query.isPending ? (
        <SkeletonTable columns={6} rows={7} label={t("loading")} />
      ) : (
        query.data && (
          <Table
            label={title}
            className="admin-problem-table"
            footer={
              <AdminPagination
                data={query.data}
                page={page}
                disabled={pending || query.isFetching}
                onChange={(nextPage) => {
                  const next = new URLSearchParams(search);
                  next.set("page", String(nextPage));
                  setSearch(next);
                }}
              />
            }
          >
            <thead>
              <tr>
                <th scope="col">{t("id")}</th>
                <th scope="col">{t("name")}</th>
                <th scope="col">{t("createdBy")}</th>
                <th scope="col">{t("difficulty")}</th>
                <th scope="col">{t("problemStatus")}</th>
                <th scope="col">{t("actions")}</th>
              </tr>
            </thead>
            <tbody>
              {!rows.length ? (
                <tr>
                  <td colSpan={6} className="admin-empty">
                    {t("empty")}
                  </td>
                </tr>
              ) : (
                rows.map((problem) => (
                  <tr key={problem.id}>
                    <td>#{problem.id}</td>
                    <td>
                      <Link
                        className="admin-title-link"
                        to={`/admin/problems/${problem.id}`}
                      >
                        {problem.title}
                      </Link>
                      <small>{problem.slug}</small>
                    </td>
                    <td>
                      {problem.createdById === null ? (
                        "-"
                      ) : (
                        <Link to={`/users/${problem.createdById}`}>
                          {problem.createdBy}
                        </Link>
                      )}
                    </td>
                    <td>
                      <span
                        className={`badge ${problem.difficulty.toLowerCase()}`}
                      >
                        {t(problem.difficulty.toLowerCase())}
                      </span>
                    </td>
                    <td>
                      <span
                        className={`badge ${problem.status === "PUBLISHED" ? "active" : "pending"}`}
                      >
                        {t(`statuses.${problem.status}`)}
                      </span>
                    </td>
                    <td>
                      <div className="admin-actions">
                        <Link
                          to={`/admin/problems/${problem.id}`}
                          className="button"
                        >
                          {t("openProblem")}
                        </Link>
                        <Link
                          to={`/admin/problems/${problem.id}/test-cases`}
                          className="button"
                        >
                          {t("testCases")}
                        </Link>
                        {canManage && (
                          <button
                            type="button"
                            className="button danger"
                            disabled={pending}
                            onClick={() => {
                              remove.reset();
                              setDeleting(problem);
                            }}
                          >
                            {t("remove")}
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </Table>
        )
      )}
      {deleting && (
        <ConfirmDialog
          title={t("removeProblem", { id: deleting.id })}
          pending={remove.isPending}
          onConfirm={() => remove.mutate(deleting.id)}
          onCancel={() => setDeleting(null)}
        >
          <p>
            <strong>{deleting.title}</strong>
          </p>
          <p>{t("removeProblemNote")}</p>
          {remove.isError && <AdminError error={remove.error} />}
        </ConfirmDialog>
      )}
    </section>
  );
}
