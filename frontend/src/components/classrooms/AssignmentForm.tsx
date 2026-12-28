import { useState } from "react";
import { useTranslation } from "react-i18next";
import { useNavigate } from "react-router-dom";
import type {
  Classroom,
  ClassroomMember,
  Assignment,
  ProblemChoice,
} from "../../types/classroom";
import {
  classroomsPath,
  toLocalDateTime,
  toIsoDate,
  languages,
} from "../../utils/classroom";
import { useClassroomAction } from "./useClassroom";
import { ClassroomList } from "./ClassroomUi";

export function AssignmentForm({
  room,
  task,
  cancel,
}: {
  room: Classroom;
  task?: Assignment;
  cancel: () => void;
}) {
  const { t } = useTranslation("classroom");
  const navigate = useNavigate();
  const path = classroomsPath + "/" + room.id;
  const [items, setItems] = useState(task?.problems || []);
  const [selectedOnly, setSelectedOnly] = useState(
    Boolean(task?.recipientIds?.length),
  );
  const [ids, setIds] = useState(task?.recipientIds || []);
  const [late, setLate] = useState(task?.allowLate || false);
  const [bank, setBank] = useState(true);
  const a = useClassroomAction<Assignment>((v) => {
    if (task) cancel();
    navigate(path + "/" + v.id, { replace: true });
  });
  return (
    <form
      className="cr-box"
      onSubmit={(e) => {
        e.preventDefault();
        const data = new FormData(e.currentTarget);
        const get = (key: string) => String(data.get(key) || "");
        const stamp = (key: "opensAt" | "dueAt" | "closesAt") =>
          toIsoDate(toLocalDateTime(task?.[key])) === toIsoDate(get(key))
            ? task?.[key]
            : toIsoDate(get(key));
        a.run(
          task ? "/assignments/" + task.id : path + "/assignments",
          {
            title: get("title"),
            description: get("description"),
            opensAt: stamp("opensAt"),
            dueAt: stamp("dueAt"),
            closesAt: late
              ? stamp("closesAt")
              : task?.closesAt && !task.allowLate
                ? stamp("dueAt")
                : null,
            allowLate: late,
            languages: data.getAll("lang"),
            maxAttempts: Number(get("attempts")) || null,
            audience: selectedOnly ? "SELECTED_MEMBERS" : "ALL_MEMBERS",
            recipientIds: selectedOnly ? ids : [],
            problems: items.map(({ problemId, points }) => ({
              problemId,
              points,
            })),
          },
          task ? "PUT" : "POST",
        );
      }}
    >
      <label>
        {t("assignmentForm.assignmentTitle")}
        <input
          required
          maxLength={255}
          name="title"
          defaultValue={task?.title}
        />
      </label>
      <label>
        {t("assignmentForm.instructions")}
        <textarea name="description" defaultValue={task?.description} />
      </label>
      <div className="cr-fields">
        <label>
          {t("assignmentForm.opens")} (UTC+7)
          <input
            type="datetime-local"
            step="1"
            name="opensAt"
            defaultValue={toLocalDateTime(task?.opensAt)}
          />
        </label>
        <label>
          {t("assignmentForm.due")} (UTC+7)
          <input
            type="datetime-local"
            step="1"
            required={late}
            name="dueAt"
            defaultValue={toLocalDateTime(task?.dueAt)}
          />
        </label>
        <label>
          {t("assignmentForm.attemptsPerProblem")}
          <input
            type="number"
            name="attempts"
            min={1}
            defaultValue={task?.maxAttempts}
            placeholder="∞"
          />
        </label>
      </div>
      <label>
        <input
          type="checkbox"
          checked={late}
          onChange={(e) => setLate(e.target.checked)}
        />{" "}
        {t("assignmentForm.allowLateSubmissions")}
      </label>
      {late && (
        <label>
          {t("assignmentForm.closes")} (UTC+7)
          <input
            type="datetime-local"
            step="1"
            name="closesAt"
            defaultValue={toLocalDateTime(task?.closesAt)}
          />
        </label>
      )}
      <div className="cr-line">
        {t("assignmentForm.allowedLanguages")}
        {languages.map((l) => (
          <label key={l}>
            <input
              type="checkbox"
              name="lang"
              value={l}
              defaultChecked={task?.languages?.includes(l)}
            />{" "}
            {l}
          </label>
        ))}
      </div>
      <label>
        {t("assignmentForm.assignTo")}
        <select
          value={selectedOnly ? "selected" : "all"}
          onChange={(e) => setSelectedOnly(e.target.value === "selected")}
        >
          <option value="all">{t("assignmentForm.allStudents")}</option>
          <option value="selected">
            {t("assignmentForm.selectedStudents")}
          </option>
        </select>
      </label>
      {selectedOnly && (
        <details open>
          <summary>
            {t("assignmentForm.selected")} · {ids.length}
          </summary>
          <div className="cr-line">
            {ids.map((id) => (
              <button
                key={id}
                type="button"
                onClick={() => setIds(ids.filter((v) => v !== id))}
              >
                #{id} ×
              </button>
            ))}
          </div>
          <ClassroomList<ClassroomMember> path={path + "/members"}>
            {(m) =>
              m.role === "STUDENT" && m.state === "ACTIVE" ? (
                <label key={m.userId}>
                  <input
                    type="checkbox"
                    checked={ids.includes(m.userId)}
                    onChange={(e) =>
                      setIds(
                        e.target.checked
                          ? [...ids, m.userId]
                          : ids.filter((id) => id !== m.userId),
                      )
                    }
                  />{" "}
                  {m.username} #{m.userId}
                </label>
              ) : null
            }
          </ClassroomList>
        </details>
      )}
      <h2>
        {t("assignmentForm.problems")} ·{" "}
        {items.reduce((n, p) => n + p.points, 0)} {t("assignmentForm.points")}
      </h2>
      {items.map((p, i) => (
        <div className="cr-line" key={p.problemId}>
          <strong className="grow">
            {i + 1}. {p.title}
          </strong>
          <input
            aria-label={t("assignmentForm.pointsLabel")}
            type="number"
            required
            min={1}
            value={p.points || ""}
            onChange={(e) =>
              setItems(
                items.map((x) =>
                  x === p ? { ...x, points: Number(e.target.value) } : x,
                ),
              )
            }
          />
          <button
            type="button"
            disabled={!i}
            aria-label={t("assignmentForm.moveUp")}
            onClick={() => {
              const next = [...items];
              next.splice(i, 1);
              next.splice(i - 1, 0, p);
              setItems(next);
            }}
          >
            ↑
          </button>
          <button
            type="button"
            onClick={() => setItems(items.filter((x) => x !== p))}
          >
            {t("assignmentForm.remove")}
          </button>
        </div>
      ))}
      <details open={!task}>
        <summary>{t("assignmentForm.addProblems")}</summary>
        <div className="cr-line">
          <button
            type="button"
            aria-pressed={bank}
            onClick={() => setBank(true)}
          >
            {t("assignmentForm.classProblems")}
          </button>
          <button
            type="button"
            aria-pressed={!bank}
            onClick={() => setBank(false)}
          >
            {t("assignmentForm.publicProblems")}
          </button>
        </div>
        <ClassroomList<ProblemChoice>
          key={String(bank)}
          path={bank ? path + "/problems?status=READY" : "/problems"}
        >
          {(p) => (
            <div key={p.id} className="cr-line">
              <span className="grow">
                #{p.id} · {p.title}
              </span>
              <button
                type="button"
                aria-label={
                  t("assignmentForm.add") + " " + p.title + " #" + p.id
                }
                disabled={items.some((x) => x.problemId === p.id)}
                onClick={() =>
                  setItems([
                    ...items,
                    { problemId: p.id, title: p.title, points: 100 },
                  ])
                }
              >
                + {t("assignmentForm.add")}
              </button>
            </div>
          )}
        </ClassroomList>
      </details>
      <div className="cr-line">
        <button
          disabled={a.busy || (selectedOnly && !ids.length)}
          className="primary"
        >
          {t("assignmentForm.saveAssignment")}
        </button>
        <button type="button" onClick={cancel}>
          {t("assignmentForm.cancel")}
        </button>
        {a.feedback}
      </div>
    </form>
  );
}
