import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useTranslation } from "react-i18next";
import { apiRequest } from "../api/http";

export type BatchScope = {
  path: string;
  assignmentId?: number;
  problemId?: number;
};

type Counts = { queued: number; pending: number; deferred: number };

export function BulkRejudge({
  scope, ids, clear,
}: {
  scope: BatchScope;
  ids: number[];
  clear: () => void;
}) {
  const { t } = useTranslation("submissionHistory");
  const client = useQueryClient();
  const { path, assignmentId, problemId } = scope;
  const request = useMutation({
    mutationFn: (selected?: number[]) =>
      apiRequest<Counts>(`/api${path}/rejudge`, {
        method: "POST",
        body: JSON.stringify({ assignmentId, problemId, ids: selected }),
      }),
    retry: false,
    onSuccess: () => {
      clear();
      return client.invalidateQueries();
    },
  });
  const target = [
    assignmentId && t("batchAssignment", { id: assignmentId }),
    problemId && t("batchProblem", { id: problemId }),
  ].filter(Boolean).join(" · ");
  function confirmBatch(selected?: number[]) {
    const label = selected
      ? t("batchSelected", { total: selected.length })
      : t("batchAll", { target });
    if (window.confirm(t("batchConfirm", { label }))) request.mutate(selected);
  }
  return (
    <div className="history-batch">
      <button type="button" className="button"
        disabled={!ids.length || request.isPending} onClick={() => confirmBatch(ids)}>
        {t("batchSelected", { total: ids.length })}
      </button>
      {target && (
        <button type="button" className="button"
          disabled={request.isPending} onClick={() => confirmBatch()}>
          {t("batchAll", { target })}
        </button>
      )}
      {request.isSuccess && <span role="status">{t("batchResult", request.data)}</span>}
      {request.isError && <span role="alert">{t("batchError")}</span>}
    </div>
  );
}
