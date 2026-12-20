import { useTranslation } from "react-i18next";
import { classroomsPath } from "../../utils/classroom";
import { useClassroomAction } from "./useClassroom";

export function ClassroomModeration() {
  const { t } = useTranslation("classroom");
  const a = useClassroomAction();
  return (
    <form
      className="cr-box"
      onSubmit={(e) => {
        e.preventDefault();
        const data = new FormData(e.currentTarget);
        const id = data.get("id");
        const suspend = data.get("action") === "suspend";
        a.run(
          classroomsPath + "/" + id + (suspend ? "/suspend" : "/unsuspend"),
          undefined,
          "POST",
          (suspend
            ? t("moderation.suspendClassroom")
            : t("moderation.unsuspendClassroom")) +
            " #" +
            id +
            "?",
        );
      }}
    >
      <label>
        {t("moderation.classroomId")}
        <input type="number" name="id" required min={1} />
      </label>
      <select name="action" aria-label={t("moderation.action")}>
        <option value="suspend">{t("moderation.suspend")}</option>
        <option value="unsuspend">{t("moderation.unsuspend")}</option>
      </select>
      <button disabled={a.busy}>{t("moderation.apply")}</button>
      {a.feedback}
    </form>
  );
}
