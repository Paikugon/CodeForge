import { useState } from "react";
import { useTranslation } from "react-i18next";
import { useAuth } from "../../context/AuthContext";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { getClassroomData } from "../../api/classrooms";
import type {
  ClassroomGrade,
  Score,
  ClassGradeRow,
} from "../../types/classroom";
import type { Page } from "../../types/page";
import { useClassroomQuery } from "./useClassroom";
import { ClassroomLoading } from "./ClassroomUi";
import TablePagination from "../ui/TablePagination";

const size = 20;

type Standing = Pick<
  ClassroomGrade,
  | "userId"
  | "username"
  | "points"
  | "maxPoints"
  | "rank"
  | "solved"
  | "problems"
  | "submissions"
>;

function columnName(index: number): string {
  let name = "";
  for (let i = index + 1; i > 0; i = Math.floor((i - 1) / 26))
    name = String.fromCharCode(65 + ((i - 1) % 26)) + name;
  return name;
}

function Cell({ score, overview }: { score: Score; overview: boolean }) {
  const { t } = useTranslation("classroom");
  const state = score.status ?? "NOT_SUBMITTED";
  if (state === "UNASSIGNED")
    return (
      <td
        className="unassigned"
        title={t("grades.unassigned")}
        aria-label={t("grades.unassigned")}
      >
        —
      </td>
    );
  const label = t(`labels.${state}`, { defaultValue: state });
  return (
    <td className={state} title={label}>
      <strong>
        {state === "NOT_SUBMITTED"
          ? "—"
          : state === "JUDGING"
            ? "…"
            : state === "SYSTEM_ERROR"
              ? "SE"
              : score.points}
      </strong>
      <small>
        {state === "NOT_SUBMITTED" ? (
          label
        ) : (
          <>
            {score.usedAttempts}{" "}
            {overview ? t("grades.submissionsLabel") : t("grades.attempts")}
            {score.acceptedLate && " · " + t("history.late")}
          </>
        )}
      </small>
    </td>
  );
}

function Matrix({
  rows,
  personal = false,
  overview = false,
}: {
  rows: Standing[];
  personal?: boolean;
  overview?: boolean;
}) {
  const { t } = useTranslation("classroom");
  const { user } = useAuth();
  const problems = rows[0]?.problems;
  if (!rows.length)
    return <div className="cr-empty">{t("common.nothingHereYet")}</div>;
  return (
    <div
      className="cr-board"
      tabIndex={0}
      role="region"
      aria-label={t("grades.board")}
    >
      <table
        aria-label={personal ? t("assignment.progress") : t("grades.board")}
      >
        <thead>
          <tr>
            {!personal && <th scope="col">{t("grades.rank")}</th>}
            <th scope="col" className="participant">
              {t("grades.participant")}
            </th>
            <th scope="col">{t("grades.total")}</th>
            <th scope="col">
              {overview ? t("grades.completed") : t("grades.solved")}
            </th>
            {problems?.map((p, i) => (
              <th scope="col" key={i} title={p.title}>
                {columnName(i)} · {p.maxPoints}
                <small>{p.title}</small>
              </th>
            ))}
            {problems && <th scope="col">{t("grades.submissions")}</th>}
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr
              key={row.userId}
              className={row.userId === user?.id ? "current" : undefined}
            >
              {!personal && (
                <td>
                  <strong className="place" data-rank={row.rank}>
                    {row.rank}
                  </strong>
                </td>
              )}
              <th scope="row" className="participant" title={row.username}>
                {row.username}
              </th>
              <td>
                <strong className="total">{row.points}</strong> /{" "}
                {row.maxPoints}
              </td>
              <td>{row.solved}</td>
              {row.problems?.map((score, i) => (
                <Cell score={score} overview={overview} key={i} />
              ))}
              {problems && <td>{row.submissions}</td>}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function BoardRefresh({
  query,
  path,
}: {
  path: string;
  query: {
    refetch: () => Promise<unknown>;
    isFetching: boolean;
    dataUpdatedAt: number;
  };
}) {
  const { t, i18n } = useTranslation("classroom");
  const client = useQueryClient();
  const { user } = useAuth();
  return (
    <div className="cr-line">
      <button
        disabled={query.isFetching}
        onClick={() => {
          void query.refetch();
          void client.invalidateQueries({
            queryKey: ["classroom", user?.id, path + "/statistics"],
          });
        }}
      >
        {t("labels.refresh")}
      </button>
      <small>
        {t("labels.updated")}{" "}
        {new Date(query.dataUpdatedAt).toLocaleTimeString(i18n.language, {
          timeZone: "Asia/Ho_Chi_Minh",
          timeZoneName: "short",
        })}
      </small>
    </div>
  );
}

export function Scoreboard({
  path,
  summary = false,
}: {
  path: string;
  summary?: boolean;
}) {
  const [page, setPage] = useState(0);

  const q = useClassroomQuery<Page<Standing>>(
    `${path}/${summary ? "leaderboard" : "grades"}?size=${size}&page=${page}`,
    () => true,
  );
  if (!q.data || q.isError) return <ClassroomLoading error={q.error} />;
  return (
    <>
      <BoardRefresh query={q} path={path} />
      <PagedBoard {...q.data} page={page} setPage={setPage} />
    </>
  );
}

function PagedBoard({
  content,
  totalElements,
  totalPages,
  page,
  setPage,
  overview = false,
}: Pick<Page<Standing>, "content" | "totalElements" | "totalPages"> & {
  page: number;
  setPage: (page: number) => void;
  overview?: boolean;
}) {
  const { t } = useTranslation("submissionHistory");

  return (
    <div>
      <Matrix rows={content} overview={overview} />
      {(page > 0 || totalPages > 1) && (
        <TablePagination
          page={page}
          pageSize={size}
          totalPages={totalPages}
          totalElements={totalElements}
          onPageChange={setPage}
          labels={{
            label: t("pagination.label"),
            previous: t("pagination.previous"),
            next: t("pagination.next"),
            results: t("pagination.results", {
              from: page * size + 1,
              to: Math.min((page + 1) * size, totalElements),
              total: totalElements,
            }),
            page: t("pagination.page", {
              current: page + 1,
              total: totalPages,
            }),
          }}
        />
      )}
    </div>
  );
}

export function Progress({ path, rank }: { path: string; rank: boolean }) {
  const { t } = useTranslation("classroom");
  const q = useClassroomQuery<ClassroomGrade>(path + "/progress/me");
  return (
    <>
      <h2>{t("assignment.progress")}</h2>
      {q.data ? (
        <Matrix rows={[q.data]} personal />
      ) : (
        <ClassroomLoading error={q.error} />
      )}
      {rank && (
        <>
          <h2>{t("assignment.leaderboard")}</h2>
          <Scoreboard path={path} summary />
        </>
      )}
    </>
  );
}

// Classroom grades arrive in user ID order. Rank the full roster before slicing a page.
async function loadStandings(path: string, signal: AbortSignal) {
  const rows: ClassGradeRow[] = [];
  const columns = new Map<number, ClassGradeRow["assignments"][number]>();
  for (let page = 0; ; page++) {
    const data = await getClassroomData<Page<ClassGradeRow>>(
      `${path}/grades?size=100&page=${page}`,
      signal,
    );
    for (const row of data.content) {
      rows.push(row);
      for (const assignment of row.assignments)
        columns.set(assignment.assignmentId, assignment);
    }
    if (page + 1 >= data.totalPages || !data.content.length) break;
  }
  rows.sort((a, b) => b.points - a.points || a.userId - b.userId);
  const assignments = [...columns.values()].sort(
    (a, b) => a.assignmentId - b.assignmentId,
  );
  let rank = 0;
  const ranked = rows.map((row, i) => {
    if (!i || row.points !== rows[i - 1].points) rank = i + 1;
    return { ...row, rank };
  });
  return { ranked, assignments };
}

export function ClassStandings({ path }: { path: string }) {
  const { user } = useAuth();
  const [page, setPage] = useState(0);
  const q = useQuery({
    queryKey: ["classroom", user?.id, path, "standings"],
    queryFn: ({ signal }) => loadStandings(path, signal),
    refetchInterval: 8000,
    refetchOnWindowFocus: "always",
    retry: false,
  });
  if (!q.data || q.isError) return <ClassroomLoading error={q.error} />;
  const { ranked, assignments } = q.data;

  const content = ranked.slice(page * size, (page + 1) * size).map((row) => {
    const byId = new Map(row.assignments.map((a) => [a.assignmentId, a]));
    const problems = assignments.map(({ assignmentId, title, maxPoints }) => {
      const a = byId.get(assignmentId);
      return {
        title,
        maxPoints,
        points: a?.points ?? 0,
        usedAttempts: a?.submissions,
        status: !a
          ? "UNASSIGNED"
          : a.completed
            ? "ACCEPTED"
            : a.points > 0
              ? "PARTIAL"
              : a.submissions
                ? "ATTEMPTED"
                : "NOT_SUBMITTED",
      };
    });
    return { ...row, solved: row.completed, problems };
  });
  return (
    <>
      <BoardRefresh query={q} path={path} />
      <PagedBoard
        overview
        content={content}
        page={page}
        setPage={setPage}
        totalElements={ranked.length}
        totalPages={Math.ceil(ranked.length / size)}
      />
    </>
  );
}
