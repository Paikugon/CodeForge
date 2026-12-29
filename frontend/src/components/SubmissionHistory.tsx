import { BulkRejudge, type BatchScope } from "./BulkRejudge";
import { useState } from "react";
import { Link } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { CheckCircle2, Clock3, FileClock, Filter } from "lucide-react";
import type { ClassroomSubmission } from "../types/classroom";
import type { Page } from "../types/page";
import Table from "./ui/Table";
import TableRow from "./ui/TableRow";
import TablePagination from "./ui/TablePagination";
import type {
  SubmissionListItem,
  SubmissionVerdict,
} from "../types/submission";
import "../styles/pages/submission-history.css";

type HistoryItem = SubmissionListItem | ClassroomSubmission;
export const verdicts: SubmissionVerdict[] = [
  "AC",
  "WA",
  "TLE",
  "MLE",
  "RE",
  "CE",
  "SE",
];
export const size = 20;

export function parseProblemId(value: string): number | undefined {
  const id = Number(value);
  return /^\d+$/.test(value) && Number.isSafeInteger(id) && id > 0
    ? id
    : undefined;
}

export function Filters({
  problemId,
  verdict,
  mine,
  onApply,
}: {
  problemId?: number;
  verdict?: SubmissionVerdict;
  mine: boolean;
  onApply: (problemId?: number, verdict?: SubmissionVerdict) => void;
}) {
  const { t } = useTranslation("submissionHistory");
  const [problem, setProblem] = useState(problemId?.toString() ?? "");
  const [result, setResult] = useState(verdict ?? "");
  const [invalid, setInvalid] = useState(false);

  return (
    <form
      className="history-filters"
      onSubmit={(event) => {
        event.preventDefault();
        const value = problem.trim();
        const id = value ? parseProblemId(value) : undefined;
        if (value && id === undefined) {
          setInvalid(true);
          return;
        }
        setInvalid(false);
        onApply(id, mine && result ? (result as SubmissionVerdict) : undefined);
      }}
    >
      <label>
        <span>{t("problemId")}</span>
        <input
          value={problem}
          inputMode="numeric"
          placeholder={t("problemPlaceholder")}
          aria-invalid={invalid}
          aria-describedby={invalid ? "history-filter-error" : undefined}
          onChange={(event) => {
            setProblem(event.target.value);
            setInvalid(false);
          }}
        />
      </label>
      {mine && (
        <label>
          <span>{t("verdict")}</span>
          <select
            value={result}
            onChange={(event) =>
              setResult(event.target.value as SubmissionVerdict | "")
            }
          >
            <option value="">{t("anyVerdict")}</option>
            {verdicts.map((value) => (
              <option key={value} value={value}>
                {value} · {t(`results.${value}`)}
              </option>
            ))}
          </select>
        </label>
      )}
      <button type="submit" className="button primary">
        <Filter size={15} aria-hidden="true" />
        {t("apply")}
      </button>
      <button
        type="button"
        className="button"
        onClick={() => {
          setProblem("");
          setResult("");
          setInvalid(false);
          onApply();
        }}
      >
        {t("reset")}
      </button>
      {invalid && (
        <p
          id="history-filter-error"
          role="alert"
          className="history-filter-error"
        >
          {t("invalidProblem")}
        </p>
      )}
    </form>
  );
}

function ResultBadge({ submission }: { submission: HistoryItem }) {
  const { t } = useTranslation("submissionHistory");
  const active =
    submission.status === "PENDING" || submission.status === "JUDGING";
  const result =
    !active && submission.status !== "FAILED" ? submission.verdict : null;
  const className = (result ?? submission.status).toLowerCase();
  return (
    <span className={`badge history-result ${className}`}>
      {active ? (
        <Clock3 size={13} aria-hidden="true" />
      ) : result === "AC" ? (
        <CheckCircle2 size={13} aria-hidden="true" />
      ) : null}
      {result ? t(`results.${result}`) : t(`status.${submission.status}`)}
    </span>
  );
}

export function HistoryTable({
  data,
  page,
  filtered,
  fetching,
  onPageChange,
  room,
  batch,
}: {
  batch?: BatchScope;
  data: Page<HistoryItem>;
  page: number;
  filtered: boolean;
  fetching: boolean;
  onPageChange: (page: number) => void;
  room?: { id: number; selected?: number; toggle: (id: number) => void };
}) {
  const { t, i18n } = useTranslation("submissionHistory");
  const { t: classT } = useTranslation("classroom");
  const [selected, setSelected] = useState<number[]>([]);
  const outOfRange = Boolean(data && page > 0 && data.content.length === 0);
  const hasActive = data?.content.some(
    (item) => item.status === "PENDING" || item.status === "JUDGING",
  );
  const formatter = new Intl.DateTimeFormat(
    i18n.language.startsWith("vi") ? "vi-VN" : "en-GB",
    {
      timeZone: "Asia/Ho_Chi_Minh",
      day: "2-digit",
      month: "2-digit",
      year: "numeric",
      hour: "2-digit",
      minute: "2-digit",
    },
  );
  return (
    <>
      {batch && data.content.length > 0 && (
        <BulkRejudge
          scope={batch}
          ids={selected.filter(id => data.content.some(row => row.id === id))}
          clear={() => setSelected([])}
        />
      )}
      <div className="history-list-heading">
        <strong>{t("count", { count: data.totalElements })}</strong>
        <span>{t("newest")}</span>
      </div>
      <Table
        label={t("title")}
        className="history-table"
        aria-busy={fetching}
        footer={
          outOfRange ? (
            <div className="history-first-page">
              <button
                type="button"
                className="button"
                onClick={() => onPageChange(0)}
              >
                {t("firstPage")}
              </button>
            </div>
          ) : (
            <TablePagination
              page={page}
              pageSize={size}
              totalPages={data.totalPages}
              totalElements={data.totalElements}
              disabled={fetching}
              onPageChange={onPageChange}
              labels={{
                label: t("pagination.label"),
                previous: t("pagination.previous"),
                next: t("pagination.next"),
                results: t("pagination.results", {
                  from: data.totalElements ? page * size + 1 : 0,
                  to: Math.min((page + 1) * size, data.totalElements),
                  total: data.totalElements,
                }),
                page: t("pagination.page", {
                  current: page + 1,
                  total: data.totalPages,
                }),
              }}
            />
          )
        }
      >
        <thead>
          <tr>
            {batch && (
              <th scope="col">
                <input type="checkbox" aria-label={t("selectPage")}
                  checked={!!data.content.length && data.content.every(row => selected.includes(row.id))}
                  onChange={e => setSelected(e.target.checked ? data.content.map(row => row.id) : [])} />
              </th>
            )}
            {(
              [
                "id",
                "problem",
                "user",
                "result",
                "language",
                "time",
                "memory",
                "date",
              ] as const
            ).map((key) => (
              <th scope="col" key={key}>
                {t(`columns.${key}`)}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {data.content.length === 0 ? (
            <tr>
              <td colSpan={batch ? 9 : 8} className="history-empty-cell">
                <FileClock size={30} aria-hidden="true" />
                <h2>
                  {t(
                    outOfRange ? "outOfRange" : filtered ? "noMatch" : "empty",
                  )}
                </h2>
                {!outOfRange && (!room || filtered) && (
                  <>
                    <p>
                      {t(filtered ? "noMatchDescription" : "emptyDescription")}
                    </p>
                    {!filtered && !room && (
                      <Link to="/problems" className="button">
                        {t("browse")}
                      </Link>
                    )}
                  </>
                )}
              </td>
            </tr>
          ) : (
            data.content.map((item) => {
              const language =
                (
                  {
                    cpp: "C++",
                    java: "Java",
                    python: "Python",
                  } as Record<string, string>
                )[item.language.toLowerCase()] ?? item.language;
              const createdAt = new Date(item.createdAt);
              return (
                <TableRow key={item.id} className="table-link-row">
                  {batch && (
                    <td>
                      <input className="row-action" type="checkbox" aria-label={t("selectSubmission", { id: item.id })}
                        checked={selected.includes(item.id)}
                        onChange={() => setSelected(previous => previous.includes(item.id)
                          ? previous.filter(id => id !== item.id) : [...previous, item.id])} />
                    </td>
                  )}
                  <td>
                    {"assignmentId" in item ? (
                      <button
                        type="button"
                        className="row-link history-id"
                        aria-label={t("open", { id: item.id })}
                        aria-expanded={room?.selected === item.id}
                        onClick={() => room?.toggle(item.id)}
                      >
                        #{item.id}
                      </button>
                    ) : (
                      <Link
                        to={`/submissions/${item.id}`}
                        className="row-link history-id"
                        aria-label={t("open", { id: item.id })}
                      >
                        #{item.id}
                      </Link>
                    )}{" "}
                  </td>
                  <td>
                    {"assignmentId" in item ? (
                      <>
                        <Link
                          className="row-action history-problem"
                          to={`/classrooms/${room?.id}/${item.assignmentId}`}
                        >
                          {classT("history.problem")} #{item.problemId}
                        </Link>
                        <small className="history-context">
                          {classT("history.assignment")} #{item.assignmentId} ·{" "}
                          {classT("history.attempt")} {item.attemptNumber}
                          {item.late && " · " + classT("history.late")}
                        </small>
                      </>
                    ) : (
                      <Link
                        to={`/problems/${item.problemId}`}
                        className="row-action history-problem"
                        aria-label={t("problem", { slug: item.slug })}
                      >
                        {item.displaySlug}
                      </Link>
                    )}{" "}
                  </td>
                  <td>
                    {item.userId > 0 ? (
                      <Link
                        to={`/users/${item.userId}`}
                        className="history-user row-action"
                        title={item.username}
                      >
                        {item.username}
                      </Link>
                    ) : (
                      <span className="history-user">
                        {item.username ?? "—"}
                      </span>
                    )}
                  </td>
                  <td>
                    <ResultBadge submission={item} />
                  </td>
                  <td>{language}</td>
                  <td className="history-number">
                    {item.executionTimeMs == null
                      ? "—"
                      : `${item.executionTimeMs} ms`}
                  </td>
                  <td className="history-number">
                    {item.memoryUsedKb == null
                      ? "—"
                      : `${(item.memoryUsedKb / 1024).toFixed(1)} MB`}
                  </td>
                  <td className="history-date">
                    {Number.isNaN(createdAt.getTime()) ? (
                      "—"
                    ) : (
                      <time dateTime={item.createdAt}>
                        {formatter.format(createdAt)}
                      </time>
                    )}
                  </td>
                </TableRow>
              );
            })
          )}
        </tbody>
      </Table>
      {hasActive && (
        <p className="history-filter-note" role="status">
          {t("activeNote")}
        </p>
      )}
      <p className="history-timezone">{t("timezone")}</p>
    </>
  );
}
