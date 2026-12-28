import { useTranslation } from "react-i18next";
import type { RunCodeResponse } from "../types/run";

function summarizeCompilerOutput(log: string) {
  const lines = log.split(/\r?\n/);
  for (const [index, line] of lines.entries()) {
    const diagnostic = line.match(
      /^\s*((?:[A-Za-z]:)?[^:]+):(\d+(?::\d+)?):\s*(?:fatal )?error:\s*(.+)$/,
    );
    if (!diagnostic) continue;

    const [, path, position, message] = diagnostic;
    const fileName = path.split(/[\\/]/).at(-1);
    const excerpt = lines.slice(index + 1, index + 4);
    const snippetEnd = excerpt.findIndex(
      (entry) => !/^\s*(?:\d+\s*)?\|/.test(entry),
    );

    return {
      location: `${fileName}:${position}`,
      message,
      snippet: excerpt
        .slice(0, snippetEnd < 0 ? excerpt.length : snippetEnd)
        .join("\n"),
    };
  }

  return {
    snippet: lines
      .filter((line) => line.trim())
      .slice(0, 4)
      .join("\n")
      .replace(/\/judger\/run\/[^/\s]+\//g, ""),
  };
}

export default function RunResult({ result }: { result: RunCodeResponse }) {
  const { t } = useTranslation();

  if (result.resultCode === null) {
    const log = result.compileOutput?.replace(/\/judger\/run\/[^/\n]+\//g, "");
    const diagnostic = log ? summarizeCompilerOutput(log) : undefined;

    return (
      <section className="live-compile-error live-run-output" role="status">
        <h3>
          <span className="live-compile-badge">CE</span>
          {t("problemDetail.codeEditor.compileError")}
        </h3>
        {diagnostic?.message && (
          <p>
            <code>{diagnostic.location}</code> {diagnostic.message}
          </p>
        )}
        {diagnostic?.snippet && <pre>{diagnostic.snippet}</pre>}
        {log?.trim() ? (
          <details>
            <summary>{t("problemDetail.codeEditor.fullCompilerLog")}</summary>
            <pre>{log}</pre>
          </details>
        ) : (
          <p>{t("problemDetail.codeEditor.noCompilerLog")}</p>
        )}
      </section>
    );
  }

  const metrics = [
    {
      label: t("submissionDetail.executionTime"),
      value:
        result.executionTimeMs === null ? "—" : `${result.executionTimeMs} ms`,
    },
    {
      label: t("submissionDetail.memory"),
      value: result.memoryUsedKb === null ? "—" : `${result.memoryUsedKb} KB`,
    },
  ];

  return (
    <section className="live-run-result" aria-live="polite">
      <div className="live-run-output">
        <h4>{t("submissionDetail.actualOutput")}</h4>
        {result.resultCode !== 0 && (
          <p role="status">
            {t(
              "submissionDetail.verdict." +
                ({ 1: "TLE", 2: "TLE", 3: "MLE", 4: "RE", 5: "SE" }[
                  result.resultCode
                ] ?? "WA"),
            )}{" "}
            {result.exitCode != null &&
              " · " + t("problemDetail.exitCode") + " " + result.exitCode}
          </p>
        )}

        {result.stdout !== null && result.stdout !== "" ? (
          <pre>
            {result.resultCode === 0
              ? result.stdout
              : result.stdout.replace(/\/judger\/run\/[^/\n]+\//g, "")}
          </pre>
        ) : (
          <p className="live-no-output">{t("submissionDetail.emptyOutput")}</p>
        )}
      </div>
      <dl className="live-run-metrics">
        {metrics.map(({ label, value }) => (
          <div key={label}>
            <dt>{label}</dt>
            <dd>{value}</dd>
          </div>
        ))}
      </dl>
    </section>
  );
}
