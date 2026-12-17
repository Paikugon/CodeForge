import { useState } from "react";
import { useMutation } from "@tanstack/react-query";
import { getAccessToken } from "../../api/http";
import type { Submission } from "../../types/submission";
import {
  date,
  List,
  Loading,
  root,
  useData,
  useText,
  type Task,
  type Room,
} from "./shared";

type Score = {
  title: string;
  points: number;
  maxPoints: number;
  status?: string;
  usedAttempts?: number;
};
type Grade = {
  userId: number;
  username: string;
  points: number;
  maxPoints: number;
  submissions: number;
  problems?: Score[];
  assignments?: Score[];
  rank?: number;
  solved: number;
};
type Statistics = {
  students: number;
  completed: number;
  submissions: number;
  notSubmitted: number;
  averagePoints?: number;
  completionRate?: number;
  problems?: {
    problemId: number;
    title: string;
    solved: number;
    acceptanceRate: number | null;
  }[];
};

function Scores({ grade: g }: { grade: Grade }) {
  const t = useText();
  return (
    <>
      {(g.problems || g.assignments)?.map((s, i) => (
        <div key={i} className="cr-line">
          <span className="grow">{s.title}</span>
          {s.status && (
            <small>
              {t(s.status)} · {s.usedAttempts} {t("lượt", "attempts")}
            </small>
          )}
          <strong>
            {s.points}/{s.maxPoints}
          </strong>
        </div>
      ))}
    </>
  );
}
export function Progress({ path }: { path: string }) {
  const q = useData<Grade>(path + "/progress/me");
  return q.data ? (
    <div className="cr-box">
      <h2>
        {q.data.points}/{q.data.maxPoints}
      </h2>
      <Scores grade={q.data} />
    </div>
  ) : (
    <Loading error={q.error} />
  );
}
export function Ranking({ path }: { path: string }) {
  const t = useText();
  return (
    <List<Grade> path={path + "/leaderboard"}>
      {(g) => (
        <div className="cr-line" key={g.userId}>
          <strong className="grow">
            #{g.rank} · {g.username}
          </strong>
          {g.solved} {t("đề đã giải", "solved")} · {g.points}/{g.maxPoints}
        </div>
      )}
    </List>
  );
}
export function Grades({
  path,
  task = false,
}: {
  path: string;
  task?: boolean;
}) {
  const t = useText();
  const q = useData<Statistics>(path + "/statistics");
  const s = q.data;
  const csv = useMutation({
    mutationFn: async () => {
      const result = await fetch("/api" + path + "/grades.csv", {
        headers: { Authorization: "Bearer " + getAccessToken() },
      });
      if (!result.ok) throw Error("HTTP " + result.status);
      const link = document.createElement("a");
      link.download = "assignment-" + path.split("/").pop() + "-grades.csv";
      link.href = URL.createObjectURL(await result.blob());
      link.click();
      setTimeout(() => URL.revokeObjectURL(link.href), 1000);
    },
  });
  return (
    <>
      {s ? (
        <>
          <div className="cr-fields">
            {[
              [t("Học viên", "Students"), s.students],
              [t("Hoàn thành", "Completed"), s.completed],
              [t("Chưa nộp", "Not submitted"), s.notSubmitted],
              [t("Bài nộp", "Submissions"), s.submissions],
              task
                ? [t("Điểm trung bình", "Average"), s.averagePoints ?? "—"]
                : [
                    t("Tỉ lệ hoàn thành", "Completion"),
                    s.completionRate == null ? "—" : s.completionRate + "%",
                  ],
            ].map(([key, value]) => (
              <div className="cr-box" key={key}>
                <small>{key}</small>
                <h2>{value}</h2>
              </div>
            ))}
          </div>
          {s.problems?.map((p) => (
            <div className="cr-line" key={p.problemId}>
              <strong className="grow">{p.title}</strong>
              {p.solved} {t("đã giải", "solved")} · AC{" "}
              {p.acceptanceRate == null ? "—" : p.acceptanceRate + "%"}
            </div>
          ))}
        </>
      ) : (
        <Loading error={q.error} />
      )}
      {task && (
        <>
          <button disabled={csv.isPending} onClick={() => csv.mutate()}>
            {t("Tải bảng điểm CSV", "Download CSV")}
          </button>
          {csv.error && <p role="alert">{csv.error.message}</p>}
        </>
      )}
      <List<Grade> path={path + "/grades"}>
        {(g) => (
          <details key={g.userId}>
            <summary>
              {g.username} · {g.points}/{g.maxPoints} · {g.submissions}{" "}
              {t("bài nộp", "submissions")}
            </summary>
            <Scores grade={g} />
          </details>
        )}
      </List>
    </>
  );
}

type Entry = Submission & {
  late: boolean;
  attemptNumber: number;
  assignmentId: number;
};
const judging = (v: Submission) => ["PENDING", "JUDGING"].includes(v.status);
export function History({ room, task }: { room: Room; task?: Task }) {
  const t = useText();
  const path = root + "/" + room.id + "/submissions";
  const [id, setId] = useState<number>();
  return (
    <>
      {id && <Result path={path + "/" + id} />}
      <List<Entry>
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
            {t("Bài tập", "Assignment")} #{v.assignmentId} ·{" "}
            {t("Đề", "Problem")} #{v.problemId} · {t("Lần", "Attempt")}{" "}
            {v.attemptNumber}
            {v.late && t("Muộn", "Late")}
            <small>{date(v.createdAt)}</small>
            <span className="cr-tag">{v.verdict || v.status}</span>
          </div>
        )}
      </List>
    </>
  );
}
function Result({ path }: { path: string }) {
  const q = useData<Submission>(path, judging);
  const s = q.data;
  return s ? (
    <div className="cr-box">
      <h2>
        #{s.id} · {s.verdict || s.status}
      </h2>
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
    <Loading error={q.error} />
  );
}
