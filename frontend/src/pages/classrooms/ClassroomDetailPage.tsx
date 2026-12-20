import { useTranslation } from "react-i18next";
import { Link, useSearchParams } from "react-router-dom";
import { Plus, ArrowRight, BookOpen } from "lucide-react";
import { useAuth } from "../../context/AuthContext";
import type {
  Classroom,
  Assignment,
  ClassroomAuditEntry,
} from "../../types/classroom";
import {
  formatDate,
  isClassroomManager,
  canEditClassroom,
} from "../../utils/classroom";
import { JoinClassroom } from "../../components/classrooms/JoinClassroom";
import { AssignmentForm } from "../../components/classrooms/AssignmentForm";
import { AssignmentPage } from "./AssignmentPage";
import { ClassroomSettings } from "../../components/classrooms/ClassroomSettings";
import {
  ClassroomMembers,
  JoinRequests,
} from "../../components/classrooms/ClassroomMembers";
import { ClassroomInvites } from "../../components/classrooms/ClassroomInvites";
import { ClassroomProblems } from "../../components/classrooms/ClassroomProblems";
import { ClassroomGrades } from "../../components/classrooms/ClassroomGrades";
import { ClassroomHistory } from "../../components/classrooms/ClassroomHistory";
import { useClassroomQuery } from "../../components/classrooms/useClassroom";
import {
  ClassroomList,
  ClassroomLoading,
  LoginLink,
  ClassroomCover,
} from "../../components/classrooms/ClassroomUi";

export function ClassroomDetailPage({
  path,
  assignmentId,
}: {
  path: string;
  assignmentId?: string;
}) {
  const { t } = useTranslation("classroom");
  const { hasToken } = useAuth();
  const [params, set] = useSearchParams();
  const q = useClassroomQuery<Classroom>(path, (room) => !!room.joinPending);
  const r = q.data;
  if (!r)
    return !hasToken && q.error ? (
      <LoginLink />
    ) : (
      <ClassroomLoading error={q.error} />
    );
  const staff = r.myRole !== "STUDENT";
  if (assignmentId && r.myRole)
    return <AssignmentPage room={r} id={assignmentId} />;
  const tabs: Record<string, string> = {
    tasks: t("detail.assignments"),
    members: t("detail.members"),
    history: t("detail.submissions"),
  };
  if (staff) tabs.grades = t("detail.grades");
  if (isClassroomManager(r)) tabs.bank = t("detail.problems");
  if (canEditClassroom(r)) {
    tabs.requests = t("detail.requests");
    tabs.invites = t("detail.invites");
  }
  if (r.myRole === "OWNER") tabs.audit = t("detail.activity");
  tabs.settings = t("detail.settings");
  const tab = params.get("tab") || "tasks";
  return (
    <>
      <div className="cr-banner">
        <ClassroomCover room={r} />
        <div className="cr-body">
          <small>
            {t(`labels.${r.visibility}`, { defaultValue: r.visibility })} ·{" "}
            {t(`labels.${r.status}`, { defaultValue: r.status })}{" "}
            {r.myRole &&
              " · " + t(`labels.${r.myRole}`, { defaultValue: r.myRole })}
          </small>
          <h1>{r.name}</h1>
          <p>{r.description}</p>
        </div>
      </div>
      {!r.myRole ? (
        !hasToken ? (
          <LoginLink />
        ) : r.joinPending ? (
          <p role="status">{t("detail.joinRequestPending")}</p>
        ) : r.joinPolicy === "INVITE_ONLY" || r.visibility === "PRIVATE" ? (
          <JoinClassroom />
        ) : (
          <JoinClassroom path={path} />
        )
      ) : (
        <>
          <nav>
            {Object.entries(tabs).map(([key, label]) => (
              <button
                key={key}
                aria-pressed={tab === key}
                onClick={() => set({ tab: key })}
              >
                {label}
              </button>
            ))}
          </nav>
          {tab === "tasks" && (
            <>
              <div className="cr-line">
                <h2>{tabs.tasks}</h2>
                {canEditClassroom(r) && (
                  <button
                    className="primary"
                    onClick={() => set({ tab: "new" })}
                  >
                    <Plus size={16} />
                    {t("detail.newAssignment")}
                  </button>
                )}
              </div>
              <ClassroomList<Assignment> path={path + "/assignments"}>
                {(a) => (
                  <Link className="cr-line" key={a.id} to={path + "/" + a.id}>
                    <BookOpen size={20} />
                    <div className="grow">
                      <strong>{a.title}</strong>
                      <small>
                        {t("detail.due")} · {formatDate(a.dueAt)}
                      </small>
                    </div>
                    <span className="cr-tag">
                      {t(`labels.${a.status}`, { defaultValue: a.status })}
                    </span>
                    <ArrowRight size={17} />
                  </Link>
                )}
              </ClassroomList>
            </>
          )}
          {tab === "new" && canEditClassroom(r) && (
            <AssignmentForm room={r} cancel={() => set({})} />
          )}
          {tab === "members" && <ClassroomMembers room={r} />}
          {tab === "settings" && <ClassroomSettings room={r} />}
          {tab === "requests" && canEditClassroom(r) && (
            <JoinRequests path={path} />
          )}
          {tab === "invites" && canEditClassroom(r) && (
            <ClassroomInvites path={path} />
          )}
          {tab === "bank" && isClassroomManager(r) && (
            <ClassroomProblems room={r} />
          )}
          {tab === "grades" && staff && <ClassroomGrades path={path} />}
          {tab === "history" && <ClassroomHistory room={r} />}
          {tab === "audit" && r.myRole === "OWNER" && (
            <ClassroomList<ClassroomAuditEntry> path={path + "/audit-logs"}>
              {(e) => (
                <div key={e.id} className="cr-line">
                  <strong>#{e.actorId}</strong>
                  {e.action} {e.targetId && "#" + e.targetId}
                  <small>{formatDate(e.createdAt)}</small>
                </div>
              )}
            </ClassroomList>
          )}
        </>
      )}
    </>
  );
}
