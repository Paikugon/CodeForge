import { assignmentStatus } from "../../utils/assignmentStatus";
import { useTranslation } from "react-i18next";
import { useQueryClient } from "@tanstack/react-query";
import type { Submission } from "../../types/submission";
import type { Page } from "../../types/page";
import ProblemWorkspace from "../workspace/ProblemWorkspace";
import type { Language } from "../CodeEditor";
import {
  runAssignmentCode,
  sendClassroomRequest,
  getClassroomData,
} from "../../api/classrooms";
import { useClassroomQuery } from "./useClassroom";
import type { ProblemDetail } from "../../types/problem";
import type { Assignment, AssignmentProgress } from "../../types/classroom";
import { languages } from "../../utils/classroom";
import { ClassroomLoading } from "./ClassroomUi";
import { ClassroomError } from "./ClassroomError";
import ProblemStatement from "../ProblemStatement";
type AssignmentProblemProps = {
  assignment: string;
  problemId: number;
  task: Assignment;
  studentId?: number;
  open: boolean;
  now: number;
  offset: number;
};

export function AssignmentProblem(props: AssignmentProblemProps) {
  const path = props.assignment + "/problems/" + props.problemId;
  const q = useClassroomQuery<ProblemDetail>(path);
  if (!q.data) return <ClassroomLoading error={q.error} />;
  if (!props.studentId) return <ProblemStatement problem={q.data} />;
  return <AssignmentWorkspace {...props} path={path} problem={q.data} />;
}

function AssignmentWorkspace({
  assignment,
  problemId,
  task,
  studentId,
  open,
  now,
  offset,
  path,
  problem,
}: AssignmentProblemProps & { path: string; problem: ProblemDetail }) {
  const client = useQueryClient();
  const { t } = useTranslation("classroom");
  const progress = useClassroomQuery<AssignmentProgress>(
    assignment + "/progress/me",
    (data) => data.problems.some((p) => p.pending > 0),
  );
  const used = progress.data?.problems.find(
    (p) => p.problemId === problemId,
  )?.usedAttempts;
  const remaining =
    task.maxAttempts == null
      ? Infinity
      : used == null || progress.isError
        ? undefined
        : Math.max(0, task.maxAttempts - used);
  const options = (task.languages?.length ? task.languages : languages).map(
    (l) => l.toLowerCase() as Language,
  );
  const prefix = "codeforge.draft/" + studentId + path + "/";
  const history = "/classrooms/" + task.classroomId + "/submissions";
  return (
    <ProblemWorkspace
      scope={prefix}
      languages={options}
      problem={problem}
      open={open}
      now={now}
      canSubmit={() => assignmentStatus(task, Date.now() + offset) !== "CLOSED"}
      deadline={
        task.status === "LATE" ? task.closesAt : task.dueAt || task.closesAt
      }
      blocked={!remaining || (remaining !== Infinity && progress.isFetching)}
      attempts={
        remaining === Infinity ? (
          t("workspace.unlimitedSubmissions")
        ) : remaining === undefined ? (
          progress.isError || progress.data ? (
            <button onClick={() => void progress.refetch()}>
              {t("errors.attemptsLoad")}
            </button>
          ) : (
            t("workspace.loadingAttempts")
          )
        ) : remaining === 0 ? (
          t("workspace.noSubmissionsLeft")
        ) : (
          t("workspace.remaining", { remaining, limit: task.maxAttempts })
        )
      }
      run={(body) => runAssignmentCode(path, body)}
      submit={async (body) => {
        try {
          return await sendClassroomRequest<Submission>(
            path + "/submissions",
            "POST",
            body,
          );
        } finally {
          void client.invalidateQueries({ queryKey: ["classroom"] });
        }
      }}
      history={(page, signal) =>
        getClassroomData<Page<Submission>>(
          `${history}?assignmentId=${task.id}&problemId=${problemId}&page=${page}&size=15`,
          signal,
        )
      }
      detail={(id, signal) =>
        getClassroomData<Submission>(history + "/" + id, signal)
      }
      error={(error) => <ClassroomError error={error} />}
    />
  );
}
