import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useTranslation } from "react-i18next";
import { apiRequest, ApiError } from "../api/http";
import type { Submission } from "../types/submission";

export function RejudgeButton({
  submission,
  path,
}: {
  submission: Submission;
  path: string;
}) {
  const { t } = useTranslation();
  const client = useQueryClient();
  const request = useMutation({
    mutationFn: () =>
      apiRequest<void>(`/api${path}/rejudge`, { method: "POST" }),
    retry: false,
    onSettled: () => client.invalidateQueries(),
  });
  if (submission.status !== "COMPLETED" && submission.status !== "FAILED")
    return null;
  return (
    <div>
      <button
        type="button"
        className="button"
        disabled={request.isPending}
        onClick={() => {
          if (
            window.confirm(
              t("submissionDetail.confirmRejudge", { id: submission.id }),
            )
          )
            request.mutate();
        }}
      >
        {t("submissionDetail.rejudge")}
      </button>
      {request.isError && (
        <p role="alert">
          {t(
            request.error instanceof ApiError && request.error.status === 409
              ? "submissionDetail.alreadyQueued"
              : "submissionDetail.rejudgeError",
          )}
        </p>
      )}
    </div>
  );
}
