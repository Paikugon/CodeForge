import { RejudgeButton } from "../RejudgeButton";
import { useState } from "react";
import { useTranslation } from "react-i18next";
import type { Submission } from "../../types/submission";
import type {
  Classroom,
  Assignment,
  ClassroomSubmission,
} from "../../types/classroom";
import {
  canEditClassroom,
  classroomsPath,
  formatDate,
} from "../../utils/classroom";
import { useClassroomQuery } from "./useClassroom";
import { ClassroomList, ClassroomLoading } from "./ClassroomUi";

const judging = (v: Submission) => ["PENDING", "JUDGING"].includes(v.status);
export function ClassroomHistory({
  room,
  task,
}: {
  room: Classroom;
  task?: Assignment;
}) {
  const { t } = useTranslation("classroom");
  const path = classroomsPath + "/" + room.id + "/submissions";
  const [id, setId] = useState<number>();
  return (
    <>
      {id && (
        <Result
          key={id}
          manager={canEditClassroom(room)}
          path={path + "/" + id}
        />
      )}
      <ClassroomList<ClassroomSubmission>
        poll={judging}
        path={path + (task ? "?assignmentId=" + task.id : "")}
      >
        {(v) => (
          <div key={v.id} className="cr-line">
            <button onClick={() => setId(v.id === id ? undefined : v.id)}>
              #{v.id}
            </button>
            <strong className="grow">
              {v.username} · {v.language}
            </strong>
            {t("history.assignment")} #{v.assignmentId} · {t("history.problem")}{" "}
            #{v.problemId} · {t("history.attempt")} {v.attemptNumber}
            {v.late && t("history.late")}
            <small>{formatDate(v.createdAt)}</small>
            <span className="cr-tag">{v.verdict || v.status}</span>
          </div>
        )}
      </ClassroomList>
    </>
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
