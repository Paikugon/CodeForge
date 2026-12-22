import { useState } from "react";
import { useTranslation } from "react-i18next";
import { useNavigate } from "react-router-dom";
import type {
  Classroom,
  AdmissionResponse,
  DirectInvite,
} from "../../types/classroom";
import { classroomsPath } from "../../utils/classroom";
import { useClassroomAction } from "./useClassroom";
import { ClassroomList } from "./ClassroomUi";

export function JoinClassroom({ path }: { path?: string }) {
  const { t } = useTranslation("classroom");
  const navigate = useNavigate();
  const [preview, setPreview] = useState<Classroom>();
  const [code, setCode] = useState("");

  const peek = useClassroomAction<Classroom>(setPreview);
  const join = useClassroomAction<AdmissionResponse>((v) => {
    if (v.state !== "PENDING") navigate(classroomsPath + "/" + v.classroomId);
  });
  const check = (value: string) => {
    join.reset();
    setCode(value);
    setPreview(undefined);
    peek.run(classroomsPath + "/preview-by-code", { code: value.trim() });
  };
  if (path)
    return (
      <>
        <button
          disabled={join.busy}
          className="primary"
          onClick={() => join.run(path + "/join")}
        >
          {t("join.joinClassroom")}
        </button>
        {join.feedback}
      </>
    );
  return (
    <>
      <form
        className="cr-line"
        onSubmit={(e) => {
          e.preventDefault();
          check(code);
        }}
      >
        <input
          required
          maxLength={32}
          value={code}
          onChange={(e) => {
            peek.reset();
            join.reset();
            setCode(e.target.value);
            setPreview(undefined);
          }}
          disabled={peek.busy || join.busy}
          placeholder={t("join.invitationCode")}
        />
        <button disabled={peek.busy || join.busy}>{t("join.preview")}</button>
      </form>
      {preview ? (
        <div className="cr-box">
          <h2>{preview.name}</h2>
          <p>{preview.description}</p>
          <button
            className="primary"
            disabled={join.busy}
            onClick={() =>
              join.run(classroomsPath + "/join-by-code", { code: code.trim() })
            }
          >
            {t("join.joinClassroom")}
          </button>
        </div>
      ) : (
        peek.feedback
      )}
      {join.feedback}
      <h2>{t("join.directInvitations")}</h2>
      <ClassroomList<DirectInvite> path={classroomsPath + "/me/invites"}>
        {(v) => (
          <div className="cr-line" key={v.id}>
            <strong className="grow">
              {t("join.classroom")} #{v.classroomId}
            </strong>
            <button
              disabled={peek.busy || join.busy}
              onClick={() => check(v.code)}
            >
              {t("join.preview")}
            </button>
          </div>
        )}
      </ClassroomList>
    </>
  );
}
