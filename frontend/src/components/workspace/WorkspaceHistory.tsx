import { formatDate } from "../../utils/classroom";
import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { useTranslation } from "react-i18next";
import { ChevronLeft, ChevronRight } from "lucide-react";
import type { Page } from "../../types/page";
import type { SubmissionListItem } from "../../types/submission";

export type HistoryLoader = (
  page: number,
  signal: AbortSignal,
) => Promise<
  Page<
    Pick<
      SubmissionListItem,
      "status" | "id" | "language" | "verdict" | "createdAt"
    >
  >
>;
export const judging = (s?: { status: string }) =>
  s?.status === "PENDING" || s?.status === "JUDGING";

export function WorkspaceHistory({
  scope,
  load,
  select,
}: {
  scope: string;
  load: HistoryLoader;
  select: (id: number) => void;
}) {
  const [page, setPage] = useState(0);
  const { t } = useTranslation();
  const q = useQuery({
    queryKey: ["workspace", scope, "history", page],
    queryFn: ({ signal }) => load(page, signal),
    retry: false,
    refetchInterval: (q) =>
      q.state.data?.content.some(judging) ? 2500 : false,
  });
  return (
    <div className="ws-history">
      {q.isError ? (
        <button onClick={() => void q.refetch()}>
          {t("submissionDetail.retry")}
        </button>
      ) : !q.data ? (
        t("submissionDetail.loading")
      ) : !q.data.content.length ? (
        t("problemDetail.empty")
      ) : (
        q.data.content.map((s) => (
          <button className="ws-entry" key={s.id} onClick={() => select(s.id)}>
            <strong className={s.verdict === "AC" ? "ws-ac" : ""}>
              {s.verdict ?? s.status}
            </strong>
            <span>
              #{s.id} · {s.language}
            </span>
            <small>{formatDate(s.createdAt)}</small>
          </button>
        ))
      )}
      {q.data && q.data.totalPages > 1 && (
        <div className="ws-row">
          <button
            aria-label={t("problemDetail.prev")}
            disabled={!page}
            onClick={() => setPage(page - 1)}
          >
            <ChevronLeft size={16} />
          </button>
          {page + 1} / {q.data.totalPages}
          <button
            aria-label={t("problemDetail.next")}
            disabled={page + 1 >= q.data.totalPages}
            onClick={() => setPage(page + 1)}
          >
            <ChevronRight size={16} />
          </button>
        </div>
      )}
    </div>
  );
}
