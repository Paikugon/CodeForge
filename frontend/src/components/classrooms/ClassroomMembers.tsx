import { useTranslation } from "react-i18next";
import { Link } from "react-router-dom";
import { useAuth } from "../../context/AuthContext";
import type {
  Classroom,
  ClassroomMember,
  JoinRequest,
} from "../../types/classroom";
import {
  classroomsPath,
  formatDate,
  canEditClassroom,
} from "../../utils/classroom";
import { useClassroomAction } from "./useClassroom";
import { ClassroomList, ClassroomOptions } from "./ClassroomUi";

export function ClassroomMembers({ room: r }: { room: Classroom }) {
  const { t } = useTranslation("classroom");
  const { user } = useAuth();
  const a = useClassroomAction();
  const path = classroomsPath + "/" + r.id;
  const owner = r.myRole === "OWNER";
  return (
    <>
      {a.feedback}
      <ClassroomList<ClassroomMember> path={path + "/members"}>
        {(m) => {
          const url = path + "/members/" + m.userId;
          const banned = m.state === "BANNED";
          const can =
            canEditClassroom(r) &&
            user?.id !== m.userId &&
            m.role !== "OWNER" &&
            (owner || m.role === "STUDENT");
          return (
            <div className="cr-line" key={m.userId}>
              <Link className="grow" to={"/users/" + m.userId}>
                {m.username} · #{m.userId}
              </Link>
              {can && owner && !banned ? (
                <>
                  <select
                    aria-label={m.username}
                    disabled={a.busy}
                    value={m.role}
                    onChange={(e) =>
                      a.run(url + "/role", { role: e.target.value }, "PATCH")
                    }
                  >
                    <ClassroomOptions
                      values={["STUDENT", "ASSISTANT", "TEACHER"]}
                    />
                  </select>
                  <button
                    disabled={a.busy}
                    onClick={() =>
                      a.run(
                        path + "/transfer-ownership",
                        { userId: m.userId },
                        "POST",
                        t("members.confirmTransfer", { username: m.username }),
                      )
                    }
                  >
                    {t("members.transfer")}
                  </button>
                </>
              ) : (
                <span className="cr-tag">
                  {t(`labels.${banned ? "BANNED" : m.role}`, {
                    defaultValue: banned ? "BANNED" : m.role,
                  })}
                </span>
              )}
              {can && (
                <>
                  {!banned && (
                    <button
                      disabled={a.busy}
                      onClick={() =>
                        a.run(
                          url,
                          undefined,
                          "DELETE",
                          t("members.confirmRemove", { username: m.username }),
                        )
                      }
                    >
                      {t("members.removeLabel")}
                    </button>
                  )}
                  <button
                    className="danger"
                    disabled={a.busy}
                    onClick={() =>
                      a.run(
                        url + (banned ? "/unban" : "/ban"),
                        undefined,
                        "POST",
                        banned
                          ? undefined
                          : t("members.confirmBan", { username: m.username }),
                      )
                    }
                  >
                    {banned ? t("members.unban") : t("members.ban")}
                  </button>
                </>
              )}
            </div>
          );
        }}
      </ClassroomList>
    </>
  );
}

export function JoinRequests({ path }: { path: string }) {
  const { t } = useTranslation("classroom");
  const a = useClassroomAction();
  return (
    <>
      {a.feedback}
      <ClassroomList<JoinRequest> path={path + "/join-requests"}>
        {(v) => (
          <div className="cr-line" key={v.id}>
            <strong className="grow">{v.username}</strong>
            {formatDate(v.createdAt)}
            <button
              className="primary"
              disabled={a.busy}
              onClick={() =>
                a.run(path + "/join-requests/" + v.id + "/approve")
              }
            >
              {t("members.approve")}
            </button>
            <button
              disabled={a.busy}
              onClick={() => a.run(path + "/join-requests/" + v.id + "/reject")}
            >
              {t("members.reject")}
            </button>
          </div>
        )}
      </ClassroomList>
    </>
  );
}
