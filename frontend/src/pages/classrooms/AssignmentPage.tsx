import { useState, useEffect } from "react";
import { Trans, useTranslation } from "react-i18next";
import { Link, useNavigate } from "react-router-dom";
import { useAuth } from "../../context/AuthContext";
import type { Classroom, Assignment } from "../../types/classroom";
import {
  classroomsPath,
  formatDate,
  toLocalDateTime,
  toIsoDate,
  canEditClassroom,
  languages,
} from "../../utils/classroom";
import { AssignmentForm } from "../../components/classrooms/AssignmentForm";
import { AssignmentProblem } from "../../components/classrooms/AssignmentWorkspace";
import {
  Progress,
  Ranking,
  ClassroomGrades,
} from "../../components/classrooms/ClassroomGrades";
import { ClassroomHistory } from "../../components/classrooms/ClassroomHistory";
import {
  useClassroomQuery,
  useClassroomAction,
} from "../../components/classrooms/useClassroom";
import { ClassroomLoading } from "../../components/classrooms/ClassroomUi";

export function AssignmentPage({ room, id }: { room: Classroom; id: string }) {
  const path = "/assignments/" + id;
  const q = useClassroomQuery<Assignment>(path);
  const task = q.data;
  const refresh = q.refetch;
  useEffect(() => {
    if (!task) return;
    const now = Date.now();
    const next = Math.min(
      ...[task.opensAt, task.dueAt, task.closesAt]
        .map((x) => Date.parse(x))
        .filter((x) => x > now),
    );
    if (!Number.isFinite(next)) return;
    const timer = setTimeout(
      () => void refresh(),
      Math.min(next - now + 500, 2147483647),
    );
    return () => clearTimeout(timer);
  }, [task, refresh, q.dataUpdatedAt]);
  const { t } = useTranslation("classroom");
  const navigate = useNavigate();
  const home = classroomsPath + "/" + room.id;
  const [tab, setTab] = useState("work");
  const [choice, select] = useState<number>();
  const selected = task?.problems?.some((p) => p.problemId === choice)
    ? choice
    : task?.problems?.[0]?.problemId;
  const { user } = useAuth();
  const a = useClassroomAction();
  const remove = useClassroomAction(() => navigate(home));
  if (!task) return <ClassroomLoading error={q.error} />;
  if (task.classroomId !== room.id)
    return (
      <p role="alert">
        <Trans ns="classroom" i18nKey="errors.404" />
      </p>
    );
  const student = room.myRole === "STUDENT";
  const status = task.status;
  const open = status === "OPEN" || status === "LATE";
  const available = !student || status !== "SCHEDULED";
  const rank =
    available &&
    status !== "DRAFT" &&
    (room.leaderboard === "ALWAYS" ||
      (room.leaderboard === "AFTER_DEADLINE" &&
        (task.dueAt
          ? Date.parse(task.dueAt) <= Date.now()
          : ["CLOSED", "ARCHIVED"].includes(status))));
  const toggle =
    status === "DRAFT"
      ? "publish"
      : open
        ? "close"
        : status === "CLOSED"
          ? "reopen"
          : "";
  const end = task.closesAt || (!task.allowLate && task.dueAt);
  const expired = status === "CLOSED" && end && Date.parse(end) <= Date.now();
  const labels: Record<string, string> = {
    publish: t("assignment.publish"),
    close: t("assignment.close"),
    reopen: t("assignment.reopen"),
  };
  return (
    <>
      <Link className="cr-back" to={home}>
        ← {room.name}
      </Link>
      <div className="cr-line">
        <h1>{task.title}</h1>
        <span className="cr-tag">
          {t(`labels.${status}`, { defaultValue: status })}
        </span>
      </div>
      <div className="cr-line">
        {t("assignment.opens")} · {formatDate(task.opensAt)}　{" "}
        {t("assignment.due")} · {formatDate(task.dueAt)}{" "}
        {task.allowLate &&
          t("assignment.lateUntil") + " " + formatDate(task.closesAt)}
      </div>
      {tab === "edit" && canEditClassroom(room) ? (
        <AssignmentForm task={task} room={room} cancel={() => setTab("work")} />
      ) : (
        <>
          {canEditClassroom(room) && (
            <div className="cr-line">
              {status !== "ARCHIVED" && (
                <button onClick={() => setTab("edit")}>
                  {t("assignment.edit")}
                </button>
              )}
              {expired ? (
                <form
                  className="cr-line"
                  onSubmit={(e) => {
                    e.preventDefault();
                    const deadline = toIsoDate(
                      String(new FormData(e.currentTarget).get("deadline")),
                    );
                    a.run(
                      path + "/reopen",
                      { deadline },
                      "POST",
                      labels.reopen + "?",
                    );
                  }}
                >
                  <label>
                    {task.allowLate
                      ? t("assignment.newLateSubmissionDeadline")
                      : t("assignment.newDeadline")}
                    <input
                      required
                      type="datetime-local"
                      name="deadline"
                      min={toLocalDateTime(
                        new Date(Date.now() + 60000).toISOString(),
                      ).slice(0, 16)}
                    />
                  </label>
                  <button className="primary" disabled={a.busy}>
                    {labels.reopen}
                  </button>
                </form>
              ) : (
                toggle && (
                  <button
                    className="primary"
                    disabled={a.busy}
                    onClick={() =>
                      a.run(
                        path + "/" + toggle,
                        undefined,
                        "POST",
                        labels[toggle] + "?",
                      )
                    }
                  >
                    {labels[toggle]}
                  </button>
                )
              )}
              {status === "CLOSED" && (
                <button
                  disabled={a.busy}
                  onClick={() =>
                    a.run(
                      path + "/archive",
                      undefined,
                      "POST",
                      t("assignment.confirmArchivePermanently"),
                    )
                  }
                >
                  {t("assignment.archive")}
                </button>
              )}
              <button
                className="danger"
                disabled={remove.busy}
                onClick={() =>
                  remove.run(
                    path,
                    undefined,
                    "DELETE",
                    t("assignment.confirmDeleteAssignment"),
                  )
                }
              >
                {t("assignment.delete")}
              </button>
              {a.feedback}
              {remove.feedback}
            </div>
          )}
          {available && (
            <>
              <nav>
                {Object.entries({
                  work: t("assignment.problems"),
                  history: t("assignment.submissions"),
                  grades: student
                    ? t("assignment.progress")
                    : t("assignment.grades"),
                  ...(rank ? { ranking: t("assignment.leaderboard") } : {}),
                }).map(([k, v]) => (
                  <button
                    key={k}
                    aria-pressed={tab === k}
                    onClick={() => setTab(k)}
                  >
                    {v}
                  </button>
                ))}
              </nav>
              <div hidden={tab !== "work"}>
                <p className="cr-desc">{task.description}</p>
                <div className="cr-line">
                  <strong>
                    {task.totalPoints} {t("assignment.points")}
                  </strong>{" "}
                  ·{" "}
                  {task.languages?.length
                    ? task.languages.join(", ")
                    : languages.join(", ")}{" "}
                  · {task.maxAttempts || "∞"}{" "}
                  {t("assignment.attemptsPerProblem")}
                </div>
                <div className="cr-line">
                  {task.problems.map((p) => (
                    <button
                      key={p.problemId}
                      aria-pressed={selected === p.problemId}
                      onClick={() => select(p.problemId)}
                    >
                      {p.title} · {p.points}
                    </button>
                  ))}
                </div>
                {selected &&
                  task.problems.some((p) => p.problemId === selected) && (
                    <AssignmentProblem
                      key={JSON.stringify([
                        user?.id,
                        path,
                        selected,
                        task.languages,
                      ])}
                      assignment={path}
                      problemId={selected}
                      task={task}
                      studentId={student ? user?.id : undefined}
                      open={open && room.status === "ACTIVE"}
                      done={() => setTab("history")}
                    />
                  )}
              </div>
              {tab === "history" && (
                <ClassroomHistory room={room} task={task} />
              )}
              {tab === "grades" &&
                (student ? (
                  <Progress path={path} />
                ) : (
                  <ClassroomGrades path={path} task />
                ))}
              {tab === "ranking" && rank && <Ranking path={path} />}
            </>
          )}
        </>
      )}
    </>
  );
}
