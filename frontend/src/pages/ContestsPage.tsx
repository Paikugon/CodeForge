import { lazy, useEffect, useState, type FormEvent } from "react";
import { useMutation, useQuery } from "@tanstack/react-query";
import { Link, useLocation, useNavigate, useParams } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { ArrowLeft, ChevronRight, Trophy } from "lucide-react";
import { useAuth } from "../context/AuthContext";
import { apiRequest } from "../api/http";
import { getProblemById, runCode } from "../api/problems";
import type { Page } from "../types/page";
import type { Submission } from "../types/submission";
import "../styles/pages/contests.css";

const ProblemWorkspace = lazy(
  () => import("../components/workspace/ProblemWorkspace"),
);
type Summary = {
  id: number;
  title: string;
  startsAt: string;
  endsAt: string;
  phase: "UPCOMING" | "RUNNING" | "ENDED";
};
type Cell = { minute: number | null; wrong: number; pending: boolean };
type Detail = {
  contest: Summary;
  registered: boolean;
  serverTime: string;
  problems: { id: number; title: string | null }[];
  standings: {
    userId: number;
    username: string;
    solved: number;
    penalty: number;
    cells: Record<number, Cell>;
  }[];
};
type Counts = { queued: number; deferred: number; pending: number };
const base = "/api/contests";
const label = (index: number) => String.fromCharCode(65 + index);

function post<T>(path: string, body?: unknown) {
  return apiRequest<T>(path, { method: "POST", body: JSON.stringify(body) });
}

export default function ContestsPage() {
  const { user, authLoading } = useAuth();
  const { contestId, problemId } = useParams();
  const { pathname } = useLocation();
  const { t } = useTranslation("contest");
  if (authLoading) return <p>{t("loading")}</p>;
  if (!user)
    return (
      <Link className="button primary" to="/login" state={{ from: pathname }}>
        {t("login")}
      </Link>
    );
  const admin = user.role === "ADMIN";
  return (
    <section className="contests">
      {contestId ? (
        <Round
          key={contestId + "/" + user.id}
          id={contestId}
          problem={problemId}
          user={user.id}
          admin={admin}
        />
      ) : (
        <Schedule admin={admin} />
      )}
    </section>
  );
}

function Timing({ item }: { item: Summary }) {
  const { t, i18n } = useTranslation("contest");
  const format = (s: string) =>
    new Date(s).toLocaleString(i18n.language, {
      dateStyle: "medium",
      timeStyle: "short",
    });
  return (
    <div className="ct-time">
      <strong className={item.phase}>{t(item.phase)}</strong>
      <span>
        {format(item.startsAt)} – {format(item.endsAt)}
      </span>
    </div>
  );
}

function Schedule({ admin }: { admin: boolean }) {
  const { t } = useTranslation("contest");
  const [page, setPage] = useState(0);
  const q = useQuery({
    queryKey: ["contests", page],
    queryFn: () => apiRequest<Page<Summary>>(base + "?page=" + page),
    refetchInterval: 15000,
  });
  return (
    <>
      <h1>
        <Trophy /> {t("title")}
      </h1>
      {admin && <CreateContest />}
      {q.isPending ? (
        t("loading")
      ) : q.isError ? (
        <p role="alert">{t("error")}</p>
      ) : (
        <>
          {q.data.empty && <p>{t("empty")}</p>}
          {q.data.content.map((item) => (
            <Link className="ct-card" key={item.id} to={"/contests/" + item.id}>
              <div>
                <b>{item.title}</b>
                <Timing item={item} />
              </div>
              <ChevronRight />
            </Link>
          ))}
          {q.data.totalPages > 1 && (
            <div className="ct-actions">
              <button
                className="button"
                disabled={!page}
                onClick={() => setPage(page - 1)}
              >
                {t("prev")}
              </button>
              {page + 1} / {q.data.totalPages}
              <button
                className="button"
                disabled={q.data.last}
                onClick={() => setPage(page + 1)}
              >
                {t("next")}
              </button>
            </div>
          )}
        </>
      )}
    </>
  );
}

function CreateContest() {
  const { t } = useTranslation("contest");
  const navigate = useNavigate();
  const create = useMutation({
    mutationFn: (body: object) => post<Summary>(base, body),
    onSuccess: (c) => navigate("/contests/" + c.id),
    retry: false,
  });
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const date = (key: string) => new Date(String(form.get(key))).toISOString();
    create.mutate({
      title: form.get("title"),
      startsAt: date("start"),
      endsAt: date("end"),
      problemIds: String(form.get("ids")).split(",").map(Number),
    });
  }
  return (
    <details className="ct-create">
      <summary>+ {t("create")}</summary>
      <form onSubmit={submit}>
        <label>
          {t("name")}
          <input name="title" required maxLength={160} />
        </label>
        <label>
          {t("start")}
          <input name="start" type="datetime-local" required />
        </label>
        <label>
          {t("end")}
          <input name="end" type="datetime-local" required />
        </label>
        <label>
          {t("ids")}
          <input
            name="ids"
            placeholder="12, 42, 17"
            required
            pattern="[0-9 ]+(,[0-9 ]+)*"
          />
        </label>
        <p>{t("hint")}</p>
        {create.isError && <p role="alert">{t("invalid")}</p>}
        <button className="button primary" disabled={create.isPending}>
          {t("create")}
        </button>
      </form>
    </details>
  );
}

function Round({
  id,
  user,
  problem,
  admin,
}: {
  id: string;
  user: number;
  problem?: string;
  admin: boolean;
}) {
  const { t } = useTranslation("contest");
  const path = base + "/" + id;
  const q = useQuery({
    queryKey: ["contest", id, user, !!problem],
    queryFn: async () => {
      const data = await apiRequest<Detail>(
        problem ? path + "?standings=false" : path,
      );
      return { ...data, offset: Date.parse(data.serverTime) - Date.now() };
    },
    refetchInterval: problem ? 30000 : 10000,
    retry: false,
  });
  const join = useMutation({
    mutationFn: () => post<void>(path + "/register"),
    onSuccess: () => q.refetch(),
    retry: false,
  });
  const rejudge = useMutation({
    mutationFn: (pid: number) =>
      post<Counts>(path + "/problems/" + pid + "/rejudge"),
    onSuccess: () => q.refetch(),
    retry: false,
  });
  const data = q.data;
  if (!data) return <p>{q.isError ? t("error") : t("loading")}</p>;
  const c = data.contest;
  const task = data.problems.find((p) => String(p.id) === problem);
  if (problem && (!task?.title || !data.registered))
    return (
      <Link className="ct-back" to={"/contests/" + id}>
        <ArrowLeft size={16} /> {c.title}
      </Link>
    );
  if (task?.title && data.registered)
    return (
      <>
        <Link className="ct-back" to={"/contests/" + id}>
          <ArrowLeft size={16} /> {c.title}
        </Link>
        <Solve
          key={task.id}
          path={path}
          pid={task.id}
          user={user}
          end={c.endsAt}
          offset={data.offset}
        />
      </>
    );
  return (
    <>
      <Link className="ct-back" to="/contests">
        <ArrowLeft size={16} /> {t("back")}
      </Link>
      <h1>{c.title}</h1>
      <Timing item={c} />
      <p>{t("rules")}</p>
      <div className="ct-actions">
        {data.registered ? (
          <b>✓ {t("joined")}</b>
        ) : (
          c.phase !== "ENDED" && (
            <button
              className="button primary"
              disabled={join.isPending}
              onClick={() => join.mutate()}
            >
              {t("join")}
            </button>
          )
        )}
        <button
          className="button"
          disabled={q.isFetching}
          onClick={() => void q.refetch()}
        >
          {t("retry")}
        </button>
      </div>
      {(join.isError || rejudge.isError || q.isError) && (
        <p role="alert">{t("error")}</p>
      )}
      <h2>{t("tasks")}</h2>
      {c.phase === "UPCOMING" && <p>{t("hidden")}</p>}
      {data.problems.map((p, i) => (
        <div className="ct-card" key={p.id}>
          {data.registered && p.title ? (
            <Link to={"/contests/" + id + "/" + p.id}>
              {label(i)} · {p.title}
            </Link>
          ) : (
            <b>
              {label(i)} · {p.title || t("unavailable")}
            </b>
          )}
          {admin && (
            <button
              className="button"
              disabled={rejudge.isPending}
              onClick={() => {
                if (window.confirm(t("confirm", { label: label(i) })))
                  rejudge.mutate(p.id);
              }}
            >
              {t("rejudge")}
            </button>
          )}
        </div>
      ))}
      {rejudge.data && <p role="status">{t("done", rejudge.data)}</p>}
      <Standings data={data} user={user} />
    </>
  );
}

function Standings({ data, user }: { data: Detail; user: number }) {
  const { t } = useTranslation("contest");
  let rank = 0;
  return (
    <>
      <h2>
        {t("board")} · {data.standings.length}
      </h2>
      {!data.standings.length ? (
        <p>{t("none")}</p>
      ) : (
        <div className="ct-table">
          <table>
            <thead>
              <tr>
                <th>#</th>
                <th>{t("player")}</th>
                <th>{t("solved")}</th>
                <th>{t("penalty")}</th>
                {data.problems.map((p, i) => (
                  <th key={p.id}>{label(i)}</th>
                ))}
              </tr>
            </thead>
            <tbody>
              {data.standings.map((row, i) => {
                const prev = data.standings[i - 1];
                if (
                  !prev ||
                  prev.solved !== row.solved ||
                  prev.penalty !== row.penalty
                )
                  rank = i + 1;
                return (
                  <tr
                    key={row.userId}
                    className={user === row.userId ? "ct-me" : ""}
                  >
                    <td>{rank}</td>
                    <td>{row.username}</td>
                    <td>
                      <b>{row.solved}</b>
                    </td>
                    <td>{row.penalty}</td>
                    {data.problems.map((p) => {
                      const cell = row.cells[p.id];
                      return (
                        <td
                          key={p.id}
                          className={cell?.minute != null ? "ct-ac" : ""}
                        >
                          {cell?.minute != null ? (
                            <>
                              +{cell.wrong || ""} <small>{cell.minute}′</small>
                            </>
                          ) : cell?.wrong ? (
                            "−" + cell.wrong
                          ) : !cell ? (
                            "·"
                          ) : (
                            ""
                          )}
                          {cell?.pending && "?"}
                        </td>
                      );
                    })}
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
      <p>{t("legend")}</p>
    </>
  );
}

function Solve({
  path,
  user,
  pid,
  offset,
  end,
}: {
  path: string;
  user: number;
  pid: number;
  offset: number;
  end: string;
}) {
  const { t } = useTranslation("contest");
  const [clock, setClock] = useState(Date.now);
  useEffect(() => {
    const timer = setInterval(() => setClock(Date.now()), 1000);
    return () => clearInterval(timer);
  }, []);
  const q = useQuery({
    queryKey: ["contest-problem", path, user, pid],
    queryFn: ({ signal }) => getProblemById(String(pid), signal),
    refetchInterval: 30000,
  });
  if (!q.data) return <p>{q.isError ? t("error") : t("loading")}</p>;
  const history = path + "/problems/" + pid + "/submissions";
  const now = clock + offset;
  return (
    <ProblemWorkspace
      scope={"codeforge.draft/" + user + history + "/"}
      problem={q.data}
      languages={["cpp", "java", "python"]}
      open={now < Date.parse(end)}
      closedMessage={t("closed")}
      now={now}
      deadline={end}
      canSubmit={() => Date.now() + offset < Date.parse(end)}
      run={(body) => runCode(String(pid), body)}
      submit={(body) => post<Submission>(history, body)}
      history={(page, signal) =>
        apiRequest<Page<Submission>>(history + "?page=" + page, { signal })
      }
      detail={(id, signal) =>
        apiRequest<Submission>(path + "/submissions/" + id, { signal })
      }
      error={() => t("error")}
    />
  );
}
