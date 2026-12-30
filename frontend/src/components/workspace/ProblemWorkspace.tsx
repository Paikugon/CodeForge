import { formatDate } from "../../utils/classroom";
import { useEffect, useState, type ReactNode } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ApiError } from "../../api/http";
import { useTranslation } from "react-i18next";
import { Link } from "react-router-dom";
import {
  BookOpen,
  History,
  Play,
  Send,
  RotateCcw,
  Maximize2,
  Minimize2,
  Check,
  Timer,
  Terminal,
  FileCode2,
} from "lucide-react";
import type { ProblemDetail } from "../../types/problem";
import type { Submission } from "../../types/submission";
import type { RunCodeRequest, RunCodeResponse } from "../../types/run";
import CodeEditor, { type Language } from "../CodeEditor";
import ProblemStatement from "../ProblemStatement";
import RunResult from "../RunResult";
import { Splitter } from "./Splitter";
import { useCodeDraft } from "./useCodeDraft";
import {
  WorkspaceHistory,
  judging,
  type HistoryLoader,
} from "./WorkspaceHistory";
import "../../styles/pages/problem-detail.css";
import "../../styles/pages/workspace.css";

type Props = {
  problem: ProblemDetail;
  scope: string;
  languages: Language[];
  run: (body: RunCodeRequest) => Promise<RunCodeResponse>;
  submit: (body: Omit<RunCodeRequest, "input">) => Promise<Submission>;
  detail: (id: number, signal: AbortSignal) => Promise<Submission>;
  history?: HistoryLoader;
  detailLink?: (id: number) => string;
  error: (error: Error) => ReactNode;
  open?: boolean;
  closedMessage?: string;
  blocked?: boolean;
  attempts?: ReactNode;
  deadline?: string;
  now?: number;
  canSubmit?: () => boolean;
};

function Countdown({ deadline, now }: { deadline: string; now: number }) {
  const remaining = Math.max(0, Math.ceil((Date.parse(deadline) - now) / 1000));
  return (
    <span className="ws-clock" title={formatDate(deadline)}>
      <Timer size={15} />
      {[
        Math.floor(remaining / 3600),
        Math.floor(remaining / 60) % 60,
        remaining % 60,
      ]
        .map((n) => String(n).padStart(2, "0"))
        .join(":")}
    </span>
  );
}

const files = { cpp: "solution.cpp", java: "Main.java", python: "solution.py" };
const labels = { cpp: "C++ 20", java: "Java 21", python: "Python 3" };

export default function ProblemWorkspace(p: Props) {
  const { t } = useTranslation();
  function judgeError(error: Error) {
    return error instanceof ApiError && error.status === 429 && error.retryAfterSeconds
      ? t("submissionDetail.cooldown", { seconds: error.retryAfterSeconds })
      : p.error(error);
  }
  const client = useQueryClient();
  const { language, sourceCode, failed, update } = useCodeDraft(
    p.scope,
    p.languages,
  );
  const [width, setWidth] = useState(45);
  const [height, setHeight] = useState(62);
  const [expanded, setExpanded] = useState(false);
  const [history, setHistory] = useState(false);
  const [tab, setTab] = useState<"input" | "output" | "submission">("input");
  const [input, setInput] = useState("");
  const [id, setId] = useState<number>();
  const samples = p.problem.testCases
    .filter((s) => s.isSample)
    .sort((a, b) => a.orderIndex - b.orderIndex || a.id - b.id);
  const run = useMutation({ mutationFn: p.run, retry: false });
  const submit = useMutation({
    mutationFn: p.submit,
    retry: false,
    onSuccess: (s) => {
      setId(s.id);
      setTab("submission");
      void client.invalidateQueries({ queryKey: ["workspace", p.scope] });
    },
  });
  const detail = useQuery({
    queryKey: ["workspace", p.scope, "detail", id],
    enabled: id != null,
    queryFn: ({ signal }) => p.detail(id!, signal),
    retry: false,
    refetchInterval: (q) => (judging(q.state.data) ? 2000 : false),
  });
  const result = detail.data;
  const finishedId = result && !judging(result) ? result.id : undefined;
  useEffect(() => {
    if (!finishedId) return;
    for (const queryKey of [
      ["auth", "me"],
      ["public-profile"],
      ["profile"],
      ["problem"],
      ["problems"],
      ["workspace", p.scope, "history"],
    ]) {
      void client.invalidateQueries({ queryKey });
    }
  }, [client, finishedId, p.scope]);

  const submittedCode =
    result?.sourceCode ??
    (submit.data?.id === id ? submit.variables?.sourceCode : undefined);
  const busy = run.isPending || submit.isPending;
  const disabled = busy || p.open === false || !sourceCode.trim();
  const toggle = t(expanded ? "problemDetail.restore" : "problemDetail.expand");
  const clear = t("problemDetail.clear");
  function change(l: Language, value?: string) {
    if (run.isError) run.reset();
    if (submit.isError) submit.reset();
    update(l, value);
  }
  const stale =
    run.variables &&
    (run.variables.language !== language ||
      run.variables.sourceCode !== sourceCode ||
      run.variables.input !== input);
  return (
    <section
      className={expanded ? "ws ws-expanded" : "ws"}
      style={{
        gridTemplateColumns: expanded
          ? "minmax(0,1fr)"
          : width + "% 12px minmax(0,1fr)",
      }}
    >
      <section className="ws-pane ws-left" hidden={expanded}>
        <div className="ws-row ws-tabs">
          <button aria-pressed={!history} onClick={() => setHistory(false)}>
            <BookOpen size={16} />
            {t("problemDetail.statement")}
          </button>
          {p.history && (
            <button aria-pressed={history} onClick={() => setHistory(true)}>
              <History size={16} />
              {t("problemDetail.history")}
            </button>
          )}
        </div>
        <div className="ws-scroll" hidden={history}>
          <ProblemStatement problem={p.problem} />
        </div>
        {history && p.history && (
          <WorkspaceHistory
            scope={p.scope}
            load={p.history}
            select={(id) => {
              if (submit.isError) submit.reset();
              setId(id);
              setTab("submission");
            }}
          />
        )}
      </section>
      {!expanded && (
        <Splitter
          vertical
          value={width}
          change={setWidth}
          label={t("problemDetail.statement")}
        />
      )}
      <section className="ws-pane ws-right">
        <div className="ws-row ws-tools">
          <span className="ws-file">
            <FileCode2 size={16} />
            {files[language]}
          </span>
          {p.open && p.deadline && (
            <Countdown now={p.now ?? Date.now()} deadline={p.deadline} />
          )}
          <select
            aria-label={t("problemDetail.codeEditor.language")}
            value={language}
            onChange={(e) => change(e.target.value as Language)}
          >
            {p.languages.map((l) => (
              <option value={l} key={l}>
                {labels[l]}
              </option>
            ))}
          </select>
          <button
            title={clear}
            aria-label={clear}
            disabled={busy || !sourceCode}
            onClick={() => {
              if (window.confirm(clear)) change(language, "");
            }}
          >
            <RotateCcw size={16} />
          </button>
          <button
            title={toggle}
            aria-label={toggle}
            onClick={() => setExpanded(!expanded)}
          >
            {expanded ? <Minimize2 size={16} /> : <Maximize2 size={16} />}
          </button>
        </div>
        <div
          className="ws-body"
          style={{ gridTemplateRows: height + "% 12px minmax(0,1fr)" }}
        >
          <div className="ws-code">
            <CodeEditor
              key={language}
              language={language}
              value={sourceCode}
              onChange={(value) => change(language, value)}
            />
          </div>
          <Splitter
            value={height}
            change={setHeight}
            label={t("problemDetail.codeEditor.code")}
          />
          <section className="ws-console">
            <div className="ws-row ws-tabs">
              <button
                aria-pressed={tab === "input"}
                onClick={() => setTab("input")}
              >
                <Terminal size={15} />
                {t("problemDetail.codeEditor.customInput")}
              </button>
              <button
                aria-pressed={tab === "output"}
                onClick={() => setTab("output")}
              >
                {t("problemDetail.codeEditor.runResult")}
              </button>
              <button
                aria-pressed={tab === "submission"}
                onClick={() => setTab("submission")}
              >
                {t("problemDetail.submission")}
              </button>
            </div>
            <div className="ws-content">
              {tab === "input" ? (
                <>
                  {samples.length > 0 && (
                    <div className="ws-samples">
                      {samples.map((s, i) => (
                        <button key={s.id} onClick={() => setInput(s.input)}>
                          {t("problemDetail.example", { number: i + 1 })}
                        </button>
                      ))}
                    </div>
                  )}
                  <textarea
                    spellCheck={false}
                    aria-label={t("problemDetail.input")}
                    placeholder={t(
                      samples.length
                        ? "problemDetail.sampleHint"
                        : "problemDetail.input",
                    )}
                    value={input}
                    onChange={(e) => setInput(e.target.value)}
                  />
                </>
              ) : tab === "output" ? (
                run.isPending ? (
                  t("problemDetail.codeEditor.running")
                ) : stale ? (
                  t("problemDetail.changed")
                ) : run.error ? (
                  <div role="alert">{judgeError(run.error)}</div>
                ) : run.data ? (
                  <RunResult result={run.data} />
                ) : (
                  t("problemDetail.runHint")
                )
              ) : submit.isPending ? (
                t("problemDetail.codeEditor.submitting")
              ) : submit.error ? (
                <div role="alert">{judgeError(submit.error)}</div>
              ) : !id ? (
                t("problemDetail.empty")
              ) : detail.error ? (
                <button onClick={() => void detail.refetch()}>
                  {t("submissionDetail.retry")}
                </button>
              ) : result ? (
                <>
                  {(result.language.toLowerCase() !== language ||
                    submittedCode !== sourceCode) && (
                    <div role="status">{t("problemDetail.previousCode")}</div>
                  )}
                  <div className="ws-row">
                    <strong className={result.verdict === "AC" ? "ws-ac" : ""}>
                      {result.verdict
                        ? result.verdict +
                          " · " +
                          t("submissionDetail.verdict." + result.verdict)
                        : t("submissionDetail.status." + result.status)}
                    </strong>
                    {p.detailLink ? (
                      <Link to={p.detailLink(id)}>#{id} ↗</Link>
                    ) : (
                      <span>#{id}</span>
                    )}
                    {result.totalTestCases != null &&
                      result.totalTestCases > 0 && (
                        <span>
                          {result.passedTestCases}/{result.totalTestCases}
                        </span>
                      )}
                    {result.executionTimeMs != null && (
                      <span>{result.executionTimeMs} ms</span>
                    )}
                    {result.memoryUsedKb != null && (
                      <span>{result.memoryUsedKb} KB</span>
                    )}
                  </div>
                  {result.compileOutput && (
                    <div>
                      {t("submissionDetail.compileOutput")}
                      <pre>
                        {result.compileOutput.replace(
                          /\/judger\/run\/[^/\n]+\//g,
                          "",
                        )}
                      </pre>
                    </div>
                  )}
                  {result.errorMessage && (
                    <div>
                      {t("submissionDetail.errorMessage")}
                      <pre>
                        {result.errorMessage.replace(
                          /\/judger\/run\/[^/\n]+\//g,
                          "",
                        )}
                      </pre>
                    </div>
                  )}
                  {result.failedOutput && (
                    <div>
                      {t("submissionDetail.actualOutput")}
                      <pre>{result.failedOutput}</pre>
                    </div>
                  )}
                </>
              ) : (
                t("submissionDetail.loading")
              )}
            </div>
          </section>
        </div>
        <div className="ws-row ws-actions">
          <div className="ws-notes">
            <span role="status">
              {failed ? (
                t("classroom:errors.draftSave")
              ) : (
                <>
                  <Check size={14} />
                  {t("classroom:workspace.draftAutosave")}
                </>
              )}
            </span>
            {p.open === false
              ? p.closedMessage ?? t("classroom:workspace.closedDraft")
              : p.attempts}
          </div>
          <button
            className="button"
            disabled={disabled}
            onClick={() => {
              if (
                input === "" &&
                samples.some((sample) => sample.input) &&
                !window.confirm(t("problemDetail.emptyInput"))
              ) {
                setTab("input");
                return;
              }
              setTab("output");
              run.mutate({ language, sourceCode, input });
            }}
          >
            <Play size={15} />
            {t(
              run.isPending
                ? "problemDetail.codeEditor.running"
                : "classroom:workspace.runCode",
            )}
          </button>
          <button
            className="button primary"
            disabled={disabled || p.blocked}
            onClick={() => {
              setTab("submission");
              if (p.canSubmit && !p.canSubmit()) return;
              submit.mutate({ language, sourceCode });
            }}
          >
            <Send size={15} />
            {t(
              submit.isPending
                ? "problemDetail.codeEditor.submitting"
                : "classroom:workspace.submit",
            )}
          </button>
        </div>
      </section>
    </section>
  );
}
