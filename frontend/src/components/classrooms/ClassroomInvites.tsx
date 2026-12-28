import { useState } from "react";
import { useTranslation } from "react-i18next";
import type { ClassroomInvite } from "../../types/classroom";
import { classroomsPath, formatDate, toIsoDate } from "../../utils/classroom";
import { useClassroomAction } from "./useClassroom";
import { ClassroomList } from "./ClassroomUi";

function InviteLink({ code }: { code: string }) {
  const { t } = useTranslation("classroom");
  const [message, setMessage] = useState("");
  const link = new URL(classroomsPath + "?tab=join", window.location.origin);
  link.hash = "invite=" + encodeURIComponent(code);
  return (
    <div className="cr-line cr-invite-link">
      <input
        className="grow"
        readOnly
        aria-label={t("invites.link")}
        value={link.href}
        onFocus={(e) => e.currentTarget.select()}
      />
      <button
        type="button"
        onClick={async () => {
          try {
            await navigator.clipboard.writeText(link.href);
            setMessage(t("invites.copied"));
          } catch {
            setMessage(t("invites.manual"));
          }
        }}
      >
        {t("invites.copy")}
      </button>
      <span role="status">{message}</span>
    </div>
  );
}

export function ClassroomInvites({ path }: { path: string }) {
  const { t } = useTranslation("classroom");
  const [direct, setDirect] = useState(false);
  const [created, setCreated] = useState<ClassroomInvite>();
  const a = useClassroomAction<ClassroomInvite | void>((v) =>
    setCreated(v || undefined),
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
            targetEmail: direct ? String(d.get("email") ?? "").trim() : null,
            maxUses: Number(d.get("uses")) || null,
            expiresAt: toIsoDate(String(d.get("expires"))),
          });
        }}
      >
        <div className="cr-line">
          {[false, true].map((mode) => (
            <button
              key={String(mode)}
              type="button"
              disabled={a.busy}
              aria-pressed={direct === mode}
              onClick={() => {
                setDirect(mode);
                setCreated(undefined);
                a.reset();
              }}
            >
              {t(mode ? "invites.direct" : "invites.link")}
            </button>
          ))}
        </div>
        <p>{t(direct ? "invites.emailHint" : "invites.hint")}</p>
        <div
          className="cr-fields"
          onChange={() => {
            if (!a.busy) {
              a.reset();
              setCreated(undefined);
            }
          }}
        >
          {direct ? (
            <label>
              {t("invites.recipientEmail")}
              <input
                key="email"
                type="email"
                name="email"
                maxLength={255}
                placeholder="student@example.com"
                required
              />
            </label>
          ) : (
            <label>
              {t("invites.useLimit")}
              <input
                key="uses"
                type="number"
                min={1}
                name="uses"
                placeholder="∞"
              />
            </label>
          )}
          <label>
            {t("invites.expires")} (UTC+7)
            <input type="datetime-local" name="expires" />
          </label>
        </div>
        <button className="primary" disabled={a.busy}>
          {t(direct ? "invites.send" : "invites.createLink")}
        </button>{" "}
        {created && !created.targetUserId && (
          <InviteLink key={created.code} code={created.code} />
        )}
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
              <>
                {" "}
                {!i.targetUserId && <InviteLink code={i.code} />}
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
              </>
            )}
          </div>
        )}
      </ClassroomList>
    </>
  );
}
