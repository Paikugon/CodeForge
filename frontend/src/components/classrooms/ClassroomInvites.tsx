import { useState } from "react";
import { useTranslation } from "react-i18next";
import type { ClassroomInvite } from "../../types/classroom";
import { formatDate, toIsoDate } from "../../utils/classroom";
import { useClassroomAction } from "./useClassroom";
import { ClassroomList } from "./ClassroomUi";

export function ClassroomInvites({ path }: { path: string }) {
  const { t } = useTranslation("classroom");
  const [code, setCode] = useState("");
  const a = useClassroomAction<ClassroomInvite | void>((v) =>
    setCode(v?.code || ""),
  );
  const url = path + "/invites";
  return (
    <>
      <form
        className="cr-box"
        onSubmit={(e) => {
          e.preventDefault();
          const d = new FormData(e.currentTarget);
          a.run(url, {
            targetUserId: Number(d.get("target")) || null,
            maxUses: Number(d.get("uses")) || null,
            expiresAt: toIsoDate(String(d.get("expires"))),
          });
        }}
      >
        <div className="cr-fields">
          <label>
            {t("invites.recipientId")}
            <input
              type="number"
              min={1}
              name="target"
              placeholder={t("invites.sharedCode")}
            />
          </label>
          <label>
            {t("invites.useLimit")}
            <input type="number" min={1} name="uses" placeholder="∞" />
          </label>
          <label>
            {t("invites.expires")}
            <input type="datetime-local" name="expires" />
          </label>
        </div>
        <button className="primary" disabled={a.busy}>
          {t("invites.createInvite")}
        </button>{" "}
        <code>{code}</code>
        {a.feedback}
      </form>
      <ClassroomList<ClassroomInvite> path={url}>
        {(i) => (
          <div className="cr-line" key={i.id}>
            <strong className="grow">{i.code}</strong>
            {i.targetUserId && "#" + i.targetUserId} {i.uses}/{i.maxUses || "∞"}{" "}
            · {formatDate(i.expiresAt)}
            {i.revoked ? (
              t("invites.revoked")
            ) : i.expiresAt && Date.parse(i.expiresAt) <= Date.now() ? (
              t("invites.expired")
            ) : i.maxUses && i.uses >= i.maxUses ? (
              t("invites.usedUp")
            ) : (
              <button
                disabled={a.busy}
                onClick={() =>
                  a.run(
                    url + "/" + i.id,
                    undefined,
                    "DELETE",
                    t("invites.confirmRevokeInvitation"),
                  )
                }
              >
                {t("invites.revoke")}
              </button>
            )}
          </div>
        )}
      </ClassroomList>
    </>
  );
}
