import { useTranslation } from "react-i18next";
import { useMutation } from "@tanstack/react-query";
import type {
  ClassroomGrade,
  ClassroomStatistics,
} from "../../types/classroom";
import { getGradeCsv } from "../../api/classrooms";
import { useClassroomQuery } from "./useClassroom";
import { ClassroomList, ClassroomLoading } from "./ClassroomUi";
import { ClassroomError } from "./ClassroomError";

function Scores({ grade: g }: { grade: ClassroomGrade }) {
  const { t } = useTranslation("classroom");
  return (
    <>
      {(g.problems || g.assignments)?.map((s, i) => (
        <div key={i} className="cr-line">
          <span className="grow">{s.title}</span>
          {s.status && (
            <small>
              {t(`labels.${s.status}`, { defaultValue: s.status })} ·{" "}
              {s.usedAttempts} {t("grades.attempts")}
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
  const q = useClassroomQuery<ClassroomGrade>(path + "/progress/me");
  return q.data ? (
    <div className="cr-box">
      <h2>
        {q.data.points}/{q.data.maxPoints}
      </h2>
      <Scores grade={q.data} />
    </div>
  ) : (
    <ClassroomLoading error={q.error} />
  );
}

export function Ranking({ path }: { path: string }) {
  const { t } = useTranslation("classroom");
  return (
    <ClassroomList<ClassroomGrade> path={path + "/leaderboard"}>
      {(g) => (
        <div className="cr-line" key={g.userId}>
          <strong className="grow">
            #{g.rank} · {g.username}
          </strong>
          {g.solved} {t("grades.solved")} · {g.points}/{g.maxPoints}
        </div>
      )}
    </ClassroomList>
  );
}

export function ClassroomGrades({
  path,
  task = false,
}: {
  path: string;
  task?: boolean;
}) {
  const { t } = useTranslation("classroom");
  const q = useClassroomQuery<ClassroomStatistics>(path + "/statistics");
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
          <div className="cr-fields">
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
          {s.problems?.map((p) => (
            <div className="cr-line" key={p.problemId}>
              <strong className="grow">{p.title}</strong>
              {p.solved} {t("grades.solvedLabel")} · AC{" "}
              {p.acceptanceRate == null ? "—" : p.acceptanceRate + "%"}
            </div>
          ))}
        </>
      ) : (
        <ClassroomLoading error={q.error} />
      )}
      {task && (
        <>
          <button disabled={csv.isPending} onClick={() => csv.mutate()}>
            {t("grades.downloadCsv")}
          </button>
          {csv.error && (
            <p role="alert">
              <ClassroomError error={csv.error} />
            </p>
          )}
        </>
      )}
      <ClassroomList<ClassroomGrade> path={path + "/grades"}>
        {(g) => (
          <details key={g.userId}>
            <summary>
              {g.username} · {g.points}/{g.maxPoints} · {g.submissions}{" "}
              {t("grades.submissionsLabel")}
            </summary>
            <Scores grade={g} />
          </details>
        )}
      </ClassroomList>
    </>
  );
}
