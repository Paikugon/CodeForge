import { useQuery } from "@tanstack/react-query";
import { sendClassroomRequest } from "../../api/classrooms";
import { useAuth } from "../../context/AuthContext";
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
import { ClassroomList, ClassroomLoading } from "./ClassroomUi";

export function JoinClassroom({
  path,
  initialCode = "",
}: {
  path?: string;
  initialCode?: string;
}) {
  const { t } = useTranslation("classroom");
  const navigate = useNavigate();
  const { user } = useAuth();
  const [selected, setSelected] = useState(initialCode);
  const [code, setCode] = useState(initialCode);

  const peek = useQuery({
    queryKey: ["invite-preview", user?.id, selected],
    enabled: !!selected && !!user,
    queryFn: () =>
      sendClassroomRequest<Classroom>(
        classroomsPath + "/preview-by-code",
        "POST",
        { code: selected },
      ),
    gcTime: 0,
    retry: false,
    refetchOnWindowFocus: false,
  });
  const preview = peek.data;
  const join = useClassroomAction<AdmissionResponse>((v) => {
    if (v.state !== "PENDING")
      navigate(classroomsPath + "/" + v.classroomId, {
        replace: !!initialCode,
      });
  });
  const check = (value: string) => {
    join.reset();
    setCode(value);
    if (value.trim() === selected) void peek.refetch();
    else setSelected(value.trim());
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
            setSelected("");
            join.reset();
            setCode(e.target.value);
          }}
          disabled={peek.isFetching || join.busy}
          placeholder={t("join.invitationCode")}
        />
        <button disabled={peek.isFetching || join.busy}>
          {t("join.preview")}
        </button>
      </form>
      {preview ? (
        <div className="cr-box">
          <h2>{preview.name}</h2>
          <p>{preview.description}</p>
          <button
            className="primary"
            disabled={join.busy}
            onClick={() =>
              join.run(classroomsPath + "/join-by-code", { code: selected })
            }
          >
            {t("join.joinClassroom")}
          </button>
        </div>
      ) : (
        selected && <ClassroomLoading error={peek.error} />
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
              disabled={peek.isFetching || join.busy}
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
