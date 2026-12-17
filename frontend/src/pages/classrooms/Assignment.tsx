import "../../styles/pages/problem-detail.css";
import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import ProblemStatement from "../../components/ProblemStatement";
import CodeEditor, { type Language } from "../../components/CodeEditor";
import type { ProblemDetail } from "../../types/problem";
import {
  date,
  editable,
  iso,
  List,
  Loading,
  root,
  time,
  useAction,
  useData,
  useText,
  type Member,
  type Room,
  type Task,
} from "./shared";
import { Grades, History, Progress, Ranking } from "./Results";

const languages = ["CPP", "JAVA", "PYTHON"];
export function TaskForm({
  room,
  task,
  cancel,
}: {
  room: Room;
  task?: Task;
  cancel: () => void;
}) {
  const t = useText(),
    navigate = useNavigate();
  const path = root + "/" + room.id;
  const [items, setItems] = useState(task?.problems || []);
  const [selectedOnly, setSelectedOnly] = useState(
    Boolean(task?.recipientIds?.length),
  );
  const [ids, setIds] = useState(task?.recipientIds || []);
  const [late, setLate] = useState(task?.allowLate || false);
  const [bank, setBank] = useState(true);
  const a = useAction<Task>((v) => {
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
          iso(time(task?.[key])) === iso(get(key))
            ? task?.[key]
            : iso(get(key));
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
        {t("Tên bài tập", "Assignment title")}
        <input
          required
          maxLength={255}
          name="title"
          defaultValue={task?.title}
        />
      </label>
      <label>
        {t("Hướng dẫn", "Instructions")}
        <textarea name="description" defaultValue={task?.description} />
      </label>
      <div className="cr-fields">
        <label>
          {t("Mở lúc", "Opens")}
          <input
            type="datetime-local"
            step="1"
            name="opensAt"
            defaultValue={time(task?.opensAt)}
          />
        </label>
        <label>
          {t("Hạn nộp", "Due")}
          <input
            type="datetime-local"
            step="1"
            required={late}
            name="dueAt"
            defaultValue={time(task?.dueAt)}
          />
        </label>
        <label>
          {t("Số lượt nộp mỗi đề", "Attempts per problem")}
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
        {t("Cho phép nộp muộn", "Allow late submissions")}
      </label>
      {late && (
        <label>
          {t("Đóng lúc", "Closes")}
          <input
            type="datetime-local"
            step="1"
            name="closesAt"
            defaultValue={time(task?.closesAt)}
          />
        </label>
      )}
      <div className="cr-line">
        {t(
          "Ngôn ngữ (bỏ trống để cho phép tất cả)",
          "Languages (leave empty for all)",
        )}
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
        {t("Giao cho", "Assign to")}
        <select
          value={selectedOnly ? "selected" : "all"}
          onChange={(e) => setSelectedOnly(e.target.value === "selected")}
        >
          <option value="all">{t("Cả lớp", "All students")}</option>
          <option value="selected">
            {t("Học viên được chọn", "Selected students")}
          </option>
        </select>
      </label>
      {selectedOnly && (
        <details open>
          <summary>
            {t("Đã chọn", "Selected")} · {ids.length}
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
          <List<Member> path={path + "/members"}>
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
          </List>
        </details>
      )}
      <h2>
        {t("Danh sách đề", "Problems")} ·{" "}
        {items.reduce((n, p) => n + p.points, 0)} {t("điểm", "points")}
      </h2>
      {items.map((p, i) => (
        <div className="cr-line" key={p.problemId}>
          <strong className="grow">
            {i + 1}. {p.title}
          </strong>
          <input
            aria-label={t("Điểm", "Points")}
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
            aria-label={t("Lên", "Move up")}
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
            {t("Bỏ", "Remove")}
          </button>
        </div>
      ))}
      <details open={!task}>
        <summary>{t("Thêm đề", "Add problems")}</summary>
        <div className="cr-line">
          <button
            type="button"
            aria-pressed={bank}
            onClick={() => setBank(true)}
          >
            {t("Đề nội bộ", "Class problems")}
          </button>
          <button
            type="button"
            aria-pressed={!bank}
            onClick={() => setBank(false)}
          >
            {t("Kho chung", "Public problems")}
          </button>
        </div>
        <List<{ id: number; title: string }>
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
                disabled={items.some((x) => x.problemId === p.id)}
                onClick={() =>
                  setItems([
                    ...items,
                    { problemId: p.id, title: p.title, points: 100 },
                  ])
                }
              >
                + {t("Thêm", "Add")}
              </button>
            </div>
          )}
        </List>
      </details>
      <div className="cr-line">
        <button
          disabled={a.busy || (selectedOnly && !ids.length)}
          className="primary"
        >
          {t("Lưu bài tập", "Save assignment")}
        </button>
        <button type="button" onClick={cancel}>
          {t("Hủy", "Cancel")}
        </button>
        {a.feedback}
      </div>
    </form>
  );
}

export function Assignment({ room, id }: { room: Room; id: string }) {
  const path = "/assignments/" + id;
  const q = useData<Task>(path);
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
  const t = useText(),
    navigate = useNavigate();
  const home = root + "/" + room.id;
  const [tab, setTab] = useState("work");
  const [selected, select] = useState<number>();
  const [codes, setCodes] = useState<Record<string, string>>({});
  const a = useAction();
  const remove = useAction(() => navigate(home));
  if (!task) return <Loading error={q.error} />;
  if (task.classroomId !== room.id) return <p>404</p>;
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
  const labels: Record<string, string> = {
    publish: t("Công bố", "Publish"),
    close: t("Đóng", "Close"),
    reopen: t("Mở lại", "Reopen"),
  };
  return (
    <>
      <Link className="cr-back" to={home}>
        ← {room.name}
      </Link>
      <div className="cr-line">
        <h1>{task.title}</h1>
        <span className="cr-tag">{t(status)}</span>
      </div>
      <div className="cr-line">
        {t("Mở", "Opens")} · {date(task.opensAt)}　 {t("Hạn nộp", "Due")} ·{" "}
        {date(task.dueAt)}{" "}
        {task.allowLate &&
          t("Nộp muộn đến", "Late until") + " " + date(task.closesAt)}
      </div>
      {tab === "edit" && editable(room) ? (
        <TaskForm task={task} room={room} cancel={() => setTab("work")} />
      ) : (
        <>
          {editable(room) && (
            <div className="cr-line">
              {status !== "ARCHIVED" && (
                <button onClick={() => setTab("edit")}>
                  {t("Chỉnh sửa", "Edit")}
                </button>
              )}
              {toggle && (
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
              )}
              {status === "CLOSED" && (
                <button
                  disabled={a.busy}
                  onClick={() =>
                    a.run(
                      path + "/archive",
                      undefined,
                      "POST",
                      t("Lưu trữ vĩnh viễn?", "Archive permanently?"),
                    )
                  }
                >
                  {t("Lưu trữ", "Archive")}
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
                    t("Xóa bài tập?", "Delete assignment?"),
                  )
                }
              >
                {t("Xóa", "Delete")}
              </button>
              {a.feedback}
              {remove.feedback}
            </div>
          )}
          {available && (
            <>
              <nav>
                {Object.entries({
                  work: t("Nội dung", "Problems"),
                  history: t("Bài nộp", "Submissions"),
                  grades: student
                    ? t("Tiến độ", "Progress")
                    : t("Bảng điểm", "Grades"),
                  ...(rank ? { ranking: t("Xếp hạng", "Leaderboard") } : {}),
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
                    {task.totalPoints} {t("điểm", "points")}
                  </strong>{" "}
                  ·{" "}
                  {task.languages?.length
                    ? task.languages.join(", ")
                    : languages.join(", ")}{" "}
                  · {task.maxAttempts || "∞"}{" "}
                  {t("lượt nộp mỗi đề", "attempts per problem")}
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
                    <Solve
                      key={selected}
                      codes={codes}
                      setCodes={setCodes}
                      path={path + "/problems/" + selected}
                      langs={task.languages}
                      submit={student && open && room.status === "ACTIVE"}
                      done={() => setTab("history")}
                    />
                  )}
              </div>
              {tab === "history" && <History room={room} task={task} />}
              {tab === "grades" &&
                (student ? (
                  <Progress path={path} />
                ) : (
                  <Grades path={path} task />
                ))}
              {tab === "ranking" && rank && <Ranking path={path} />}
            </>
          )}
        </>
      )}
    </>
  );
}

function Solve({
  path,
  langs,
  submit,
  done,
  codes,
  setCodes,
}: {
  codes: Record<string, string>;
  setCodes: (next: Record<string, string>) => void;
  path: string;
  langs: string[];
  submit: boolean;
  done: () => void;
}) {
  const q = useData<ProblemDetail>(path);
  const t = useText(),
    a = useAction(done);
  const options = langs?.length ? langs : languages;
  const [language, setLanguage] = useState<Language>(
    options[0].toLowerCase() as Language,
  );
  const draftKey = path + "/" + language;
  const sourceCode = codes[draftKey] || "";
  if (!q.data) return <Loading error={q.error} />;
  return (
    <div className={submit ? "cr-solve" : ""}>
      <ProblemStatement problem={q.data} />
      {submit && (
        <div className="cr-box">
          <select
            aria-label={t("Ngôn ngữ", "Language")}
            value={language}
            onChange={(e) => setLanguage(e.target.value as Language)}
          >
            {options.map((l) => (
              <option key={l} value={l.toLowerCase()}>
                {l}
              </option>
            ))}
          </select>
          <CodeEditor
            language={language}
            value={sourceCode}
            onChange={(s) => setCodes({ ...codes, [draftKey]: s })}
          />
          <button
            className="primary"
            disabled={!sourceCode.trim() || a.busy}
            onClick={() =>
              a.run(path + "/submissions", { sourceCode, language })
            }
          >
            {t("Nộp bài", "Submit")}
          </button>
          {a.feedback}
        </div>
      )}
    </div>
  );
}
