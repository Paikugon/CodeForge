import { useState } from "react";
import { Trans, useTranslation } from "react-i18next";
import { useMutation } from "@tanstack/react-query";
import type { ProblemDetail } from "../../types/problem";
import type { Assignment, AssignmentProgress } from "../../types/classroom";
import { languages } from "../../utils/classroom";
import { runAssignmentCode } from "../../api/classrooms";
import { useClassroomQuery, useClassroomAction } from "./useClassroom";
import { ClassroomLoading } from "./ClassroomUi";
import { ClassroomError } from "./ClassroomError";
import ProblemStatement from "../ProblemStatement";
import CodeEditor, { type Language } from "../CodeEditor";
import RunResult from "../RunResult";

type AssignmentProblemProps = {
  assignment: string;
  problemId: number;
  task: Assignment;
  studentId?: number;
  open: boolean;
  done: () => void;
};

export function AssignmentProblem(props: AssignmentProblemProps) {
  const path = props.assignment + "/problems/" + props.problemId;
  const q = useClassroomQuery<ProblemDetail>(path);
  if (!q.data) return <ClassroomLoading error={q.error} />;
  return (
    <div className={props.studentId ? "cr-solve" : ""}>
      <ProblemStatement problem={q.data} />
      {props.studentId && <AssignmentWorkspace {...props} path={path} />}
    </div>
  );
}

export function AssignmentWorkspace({
  assignment,
  problemId,
  task,
  studentId,
  open,
  done,
  path,
}: AssignmentProblemProps & { path: string }) {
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
  const submit = useClassroomAction(done, () => void progress.refetch());
  const options = (task.languages?.length ? task.languages : languages).map(
    (l) => l.toLowerCase() as Language,
  );
  const prefix = "codeforge.draft/" + studentId + path + "/";
  const [language, setLanguage] = useState<Language>(() => {
    try {
      return (
        options.find((l) => l === localStorage.getItem(prefix + "language")) ??
        options[0]
      );
    } catch {
      return options[0];
    }
  });
  const [drafts, setDrafts] = useState<Record<string, string>>(() => {
    try {
      return Object.fromEntries(
        options.map((l) => [l, localStorage.getItem(prefix + l) ?? ""]),
      );
    } catch {
      return {};
    }
  });
  const [saveFailed, setSaveFailed] = useState(false);
  const sourceCode = drafts[language] ?? "";
  const [input, setInput] = useState("");
  const run = useMutation({
    mutationFn: () => runAssignmentCode(path, { sourceCode, language, input }),
  });
  function edit(value: string) {
    run.reset();
    setDrafts((prev) => ({ ...prev, [language]: value }));
    try {
      localStorage.setItem(prefix + language, value);
      localStorage.setItem(prefix + "language", language);
      setSaveFailed(false);
    } catch {
      setSaveFailed(true);
    }
  }
  const disabled = !open || !sourceCode.trim() || submit.busy || run.isPending;
  return (
    <div className="cr-box">
      <div className="cr-line">
        <select
          aria-label={t("workspace.language")}
          value={language}
          onChange={(e) => {
            run.reset();
            setLanguage(e.target.value as Language);
          }}
        >
          {options.map((l) => (
            <option key={l} value={l}>
              {l.toUpperCase()}
            </option>
          ))}
        </select>
        <small role="status">
          {saveFailed ? (
            <Trans ns="classroom" i18nKey="errors.draftSave" />
          ) : (
            t("workspace.draftAutosave")
          )}
        </small>
      </div>
      <CodeEditor
        key={language}
        language={language}
        value={sourceCode}
        onChange={edit}
      />
      {!open ? (
        <p role="status">{t("workspace.closedDraft")}</p>
      ) : (
        <>
          <label>
            {t("workspace.customInput")}
            <textarea
              rows={3}
              value={input}
              onChange={(e) => {
                run.reset();
                setInput(e.target.value);
              }}
            />
          </label>
          <div className="cr-line">
            <button disabled={disabled} onClick={() => run.mutate()}>
              {run.isPending ? t("workspace.running") : t("workspace.runCode")}
            </button>
            <button
              className="primary"
              disabled={
                disabled ||
                !remaining ||
                (remaining !== Infinity && progress.isFetching)
              }
              onClick={() =>
                submit.run(path + "/submissions", { sourceCode, language })
              }
            >
              {t("workspace.submit")}
            </button>
          </div>
          <small role="status">
            {remaining === Infinity ? (
              t("workspace.unlimitedSubmissions")
            ) : remaining === undefined ? (
              progress.isError || progress.data ? (
                <button onClick={() => void progress.refetch()}>
                  {<Trans ns="classroom" i18nKey="errors.attemptsLoad" />}
                </button>
              ) : (
                t("workspace.loadingAttempts")
              )
            ) : remaining === 0 ? (
              t("workspace.noSubmissionsLeft")
            ) : (
              t("workspace.remaining", { remaining, limit: task.maxAttempts })
            )}
            {" · "}
            {t("workspace.freeRuns")}
          </small>
          {run.error && (
            <p role="alert">
              <ClassroomError error={run.error} />
            </p>
          )}
          {run.data && <RunResult result={run.data} />}
          {submit.feedback}
        </>
      )}
    </div>
  );
}
