import { useTranslation } from "react-i18next";
import { Link } from "react-router-dom";
import { useAuth } from "../../context/AuthContext";
import type { Classroom, ClassroomProblem } from "../../types/classroom";
import { classroomsPath, canEditClassroom } from "../../utils/classroom";
import { useClassroomAction } from "./useClassroom";
import { ClassroomList } from "./ClassroomUi";

export function ClassroomProblems({ room: r }: { room: Classroom }) {
  const { t } = useTranslation("classroom");
  const a = useClassroomAction();
  return (
    <>
      {canEditClassroom(r) && (
        <Link className="cr-btn" to={"/admin/problems/new?classroomId=" + r.id}>
          {t("problems.createClassProblem")}
        </Link>
      )}
      {a.feedback}
      <ClassroomList<ClassroomProblem>
        path={classroomsPath + "/" + r.id + "/problems"}
      >
        {(p) => (
          <div className="cr-line" key={p.id}>
            <strong className="grow">
              #{p.id} · {p.title}
            </strong>
            <span className="cr-tag">
              {t(`labels.${p.status}`, { defaultValue: p.status })}
            </span>
            {canEditClassroom(r) && <ProblemActions problem={p} action={a} />}
          </div>
        )}
      </ClassroomList>
    </>
  );
}

function ProblemActions({
  problem: p,
  action: a,
}: {
  problem: ClassroomProblem;
  action: ReturnType<typeof useClassroomAction<void>>;
}) {
  const { t } = useTranslation("classroom");
  const draft = p.status === "DRAFT";
  const { user } = useAuth();
  return (
    <>
      {draft && (
        <Link to={"/admin/problems/" + p.id}>{t("problems.edit")}</Link>
      )}
      <button
        disabled={a.busy}
        onClick={() =>
          a.run("/problems/" + p.id + (draft ? "/ready" : "/reopen-draft"))
        }
      >
        {draft ? t("problems.markReady") : t("problems.reopenDraft")}
      </button>
      {!draft && p.createdById === user?.id && (
        <button
          disabled={a.busy}
          onClick={() => {
            const slug = window.prompt(t("problems.publicDraftSlug"))?.trim();
            if (slug) a.run("/problems/" + p.id + "/public-draft", { slug });
          }}
        >
          {t("problems.copyToPublicDrafts")}
        </button>
      )}
      <button
        disabled={a.busy}
        className="danger"
        onClick={() =>
          a.run(
            "/problems/" + p.id,
            undefined,
            "DELETE",
            t("problems.confirmDeleteProblem", { id: p.id }),
          )
        }
      >
        {t("problems.delete")}
      </button>
    </>
  );
}
