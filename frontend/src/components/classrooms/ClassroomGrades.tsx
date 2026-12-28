import { Scoreboard, ClassStandings } from "./Scoreboard";
import { useTranslation } from "react-i18next";
import { useMutation } from "@tanstack/react-query";
import type { ClassroomStatistics } from "../../types/classroom";
import { getGradeCsv } from "../../api/classrooms";
import { useClassroomQuery } from "./useClassroom";
import { ClassroomLoading } from "./ClassroomUi";
import { ClassroomError } from "./ClassroomError";

export function ClassroomGrades({
  path,
  task = false,
}: {
  path: string;
  task?: boolean;
}) {
  const { t } = useTranslation("classroom");
  const q = useClassroomQuery<ClassroomStatistics>(
    path + "/statistics",
    () => true,
  );
  const s = q.data;
  const csv = useMutation({
    mutationFn: async () => {
      const csvFile = await getGradeCsv(path);
      const link = document.createElement("a");
      link.download = "assignment-" + path.split("/").pop() + "-grades.csv";
      link.href = URL.createObjectURL(csvFile);
      link.click();
      setTimeout(() => URL.revokeObjectURL(link.href), 1000);
    },
  });
  return (
    <>
      {s ? (
        <>
          <div className="cr-fields cr-metrics">
            {[
              [t("grades.students"), s.students],
              [t("grades.completed"), s.completed],
              [t("grades.notSubmitted"), s.notSubmitted],
              [t("grades.submissions"), s.submissions],
              task
                ? [t("grades.average"), s.averagePoints ?? "—"]
                : [
                    t("grades.completion"),
                    s.completionRate == null ? "—" : s.completionRate + "%",
                  ],
            ].map(([key, value]) => (
              <div className="cr-box" key={key}>
                <small>{key}</small>
                <h2>{value}</h2>
              </div>
            ))}
          </div>
          {s.problems?.length ? (
            <details>
              <summary>{t("assignment.problems")}</summary>
              {s.problems.map((p) => (
                <div className="cr-line" key={p.problemId}>
                  <strong className="grow">{p.title}</strong>
                  {p.solved} {t("grades.solvedLabel")} · AC{" "}
                  {p.acceptanceRate == null ? "—" : p.acceptanceRate + "%"}
                </div>
              ))}
            </details>
          ) : null}
        </>
      ) : (
        <ClassroomLoading error={q.error} />
      )}
      {task && (
        <>
          <button
            className="cr-export"
            disabled={csv.isPending}
            onClick={() => csv.mutate()}
          >
            {t("grades.downloadCsv")}
          </button>
          {csv.error && (
            <p role="alert">
              <ClassroomError error={csv.error} />
            </p>
          )}
        </>
      )}
      {task ? (
        <Scoreboard path={path} />
      ) : (
        <ClassStandings key={path} path={path} />
      )}
    </>
  );
}
