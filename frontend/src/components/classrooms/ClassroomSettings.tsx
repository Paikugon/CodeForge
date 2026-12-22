import { useTranslation } from "react-i18next";
import { useNavigate } from "react-router-dom";
import type { Classroom } from "../../types/classroom";
import { classroomsPath, canEditClassroom } from "../../utils/classroom";
import { useClassroomAction } from "./useClassroom";
import { ClassroomOptions } from "./ClassroomUi";

export function ClassroomForm({ room: r }: { room?: Classroom }) {
  const { t } = useTranslation("classroom");
  const navigate = useNavigate();
  const a = useClassroomAction<Classroom>((v) => {
    if (!r) navigate(classroomsPath + "/" + v.id);
  });
  return (
    <form
      className="cr-box"
      onSubmit={(e) => {
        e.preventDefault();
        const data = Object.fromEntries(new FormData(e.currentTarget));
        a.run(
          r ? classroomsPath + "/" + r.id : classroomsPath,
          { ...data, capacity: Number(data.capacity) || null },
          r ? "PUT" : "POST",
        );
      }}
    >
      <h2>{r ? t("settings.classDetails") : t("settings.createClassroom")}</h2>
      <label>
        {t("settings.className")}
        <input name="name" required maxLength={120} defaultValue={r?.name} />
      </label>
      <label>
        {t("settings.description")}
        <textarea
          name="description"
          maxLength={3000}
          defaultValue={r?.description}
        />
      </label>
      <label>
        {t("settings.coverImageUrl")}
        <input
          name="coverUrl"
          type="url"
          maxLength={500}
          defaultValue={r?.coverUrl}
        />
      </label>
      {(!r || r.myRole === "OWNER") && (
        <div className="cr-fields">
          <label>
            {t("settings.visibility")}
            <select name="visibility" defaultValue={r?.visibility}>
              <ClassroomOptions values={["PRIVATE", "UNLISTED", "PUBLIC"]} />
            </select>
          </label>
          <label>
            {t("settings.admission")}
            <select name="joinPolicy" defaultValue={r?.joinPolicy}>
              <ClassroomOptions
                values={["INVITE_ONLY", "APPROVAL_REQUIRED", "OPEN"]}
              />
            </select>
          </label>
          <label>
            {t("settings.leaderboard")}
            <select name="leaderboard" defaultValue={r?.leaderboard}>
              <ClassroomOptions
                values={["DISABLED", "ALWAYS", "AFTER_DEADLINE"]}
              />
            </select>
          </label>
          <label>
            {t("settings.capacity")}
            <input
              name="capacity"
              type="number"
              min={1}
              defaultValue={r?.capacity}
              placeholder="∞"
            />
          </label>
        </div>
      )}
      <button className="primary" disabled={a.busy}>
        {t("settings.save")}
      </button>
      {a.feedback}
    </form>
  );
}

export function ClassroomSettings({ room: r }: { room: Classroom }) {
  const { t } = useTranslation("classroom");
  const navigate = useNavigate();
  const a = useClassroomAction(() => navigate(classroomsPath));
  const path = classroomsPath + "/" + r.id;
  const active = r.status === "ACTIVE";
  return (
    <>
      {canEditClassroom(r) && <ClassroomForm room={r} />}
      <div className="cr-line">
        {r.myRole === "OWNER" ? (
          <>
            <button
              disabled={a.busy}
              onClick={() =>
                a.run(
                  path + (active ? "/archive" : "/restore"),
                  undefined,
                  "POST",
                  active ? t("settings.confirmArchiveClassroom") : undefined,
                )
              }
            >
              {active ? t("settings.archive") : t("settings.restore")}
            </button>
            <button
              className="danger"
              disabled={a.busy}
              onClick={() =>
                a.run(
                  path,
                  undefined,
                  "DELETE",
                  t("settings.confirmDeleteClassroom", { name: r.name }),
                )
              }
            >
              {t("settings.deleteClassroom")}
            </button>
          </>
        ) : (
          active && (
            <button
              disabled={a.busy}
              onClick={() =>
                a.run(
                  path + "/leave",
                  undefined,
                  "POST",
                  t("settings.confirmLeaveThisClassroom"),
                )
              }
            >
              {t("settings.leaveClassroom")}
            </button>
          )
        )}
        {a.feedback}
      </div>
    </>
  );
}
