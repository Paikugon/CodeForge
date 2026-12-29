import { HistoryTable, Filters, size } from "../SubmissionHistory";
import { RefreshCw } from "lucide-react";
import { SkeletonTable } from "../ui/Skeleton";
import type { Page } from "../../types/page";
import { RejudgeButton } from "../RejudgeButton";
import { useState } from "react";
import { useTranslation } from "react-i18next";
import type { Submission } from "../../types/submission";
import type {
  Classroom,
  Assignment,
  ClassroomSubmission,
} from "../../types/classroom";
import { canEditClassroom, classroomsPath } from "../../utils/classroom";
import { useClassroomQuery } from "./useClassroom";
import { ClassroomLoading } from "./ClassroomUi";

const judging = (v: Pick<Submission, "status">) =>
  ["PENDING", "JUDGING"].includes(v.status);
export function ClassroomHistory({
  room,
  task,
}: {
  room: Classroom;
  task?: Assignment;
}) {
  const { t } = useTranslation("submissionHistory");
  const path = classroomsPath + "/" + room.id + "/submissions";
  const [id, setId] = useState<number>();

  const [page, setPage] = useState(0);
  const [problemId, setProblemId] = useState<number>();
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
  });
  if (task) params.set("assignmentId", String(task.id));
  if (problemId) params.set("problemId", String(problemId));
  const query = useClassroomQuery<Page<ClassroomSubmission>>(
    path + "?" + params,
    (data) => data.content.some(judging),
  );
  function changePage(value: number) {
    setPage(value);
    setId(undefined);
  }
  return (
    <section className="live-submission-history">
      <div className="history-heading">
        <div>
          <h2>{t("title")}</h2>
          <p>{t("description")}</p>
        </div>
        <button
          type="button"
          className="button"
          disabled={query.isFetching}
          onClick={() => void query.refetch()}
        >
          <RefreshCw
            size={15}
            className={query.isFetching ? "spin" : undefined}
          />
          {t("refresh")}
        </button>
      </div>
      <Filters
        mine={false}
        problemId={problemId}
        onApply={(value) => {
          setProblemId(value);
          changePage(0);
        }}
      />
      {query.isPending ? (
        <SkeletonTable columns={8} rows={6} label={t("loading")} />
      ) : query.isError ? (
        <ClassroomLoading error={query.error} />
      ) : (
        <>
          {id && (
            <Result
              key={id}
              manager={canEditClassroom(room)}
              path={path + "/" + id}
            />
          )}

          <HistoryTable
            key={path + "?" + params}
            batch={canEditClassroom(room) ? { path, assignmentId: task?.id, problemId } : undefined}
            data={query.data}
            page={page}
            filtered={!!problemId}
            fetching={query.isFetching}
            onPageChange={changePage}
            room={{
              id: room.id,
              selected: id,
              toggle: (value) => setId(value === id ? undefined : value),
            }}
          />
        </>
      )}
    </section>
  );
}
function Result({ path, manager }: { path: string; manager: boolean }) {
  const q = useClassroomQuery<Submission>(path, judging);
  const s = q.data;
  return s ? (
    <div className="cr-box">
      <h2>
        #{s.id} · {s.verdict || s.status}
      </h2>
      {manager && <RejudgeButton submission={s} path={path} />}
      {s.passedTestCases != null && (
        <p>
          {s.passedTestCases}/{s.totalTestCases} · {s.executionTimeMs} ms ·{" "}
          {s.memoryUsedKb} KB
        </p>
      )}
      <pre>{s.compileOutput || s.errorMessage || s.failedOutput}</pre>
      {s.failedTestCase && (
        <pre>{JSON.stringify(s.failedTestCase, null, 2)}</pre>
      )}
      <pre>{s.sourceCode}</pre>
    </div>
  ) : (
    <ClassroomLoading error={q.error} />
  );
}
