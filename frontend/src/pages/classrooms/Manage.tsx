import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { useAuth } from "../../context/AuthContext";
import {
  date,
  editable,
  iso,
  List,
  Options,
  root,
  useAction,
  useText,
  type Room,
  type Member,
} from "./shared";

export function RoomForm({ room: r }: { room?: Room }) {
  const t = useText(),
    navigate = useNavigate();
  const a = useAction<Room>((v) => {
    if (!r) navigate(root + "/" + v.id);
  });
  return (
    <form
      className="cr-box"
      onSubmit={(e) => {
        e.preventDefault();
        const data = Object.fromEntries(new FormData(e.currentTarget));
        a.run(
          r ? root + "/" + r.id : root,
          { ...data, capacity: Number(data.capacity) || null },
          r ? "PUT" : "POST",
        );
      }}
    >
      <h2>
        {r
          ? t("Thông tin lớp", "Class details")
          : t("Tạo lớp học", "Create classroom")}
      </h2>
      <label>
        {t("Tên lớp", "Class name")}
        <input name="name" required maxLength={120} defaultValue={r?.name} />
      </label>
      <label>
        {t("Mô tả", "Description")}
        <textarea
          name="description"
          maxLength={3000}
          defaultValue={r?.description}
        />
      </label>
      <label>
        {t("Liên kết ảnh bìa", "Cover image URL")}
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
            {t("Hiển thị", "Visibility")}
            <select name="visibility" defaultValue={r?.visibility}>
              <Options values={["PRIVATE", "UNLISTED", "PUBLIC"]} />
            </select>
          </label>
          <label>
            {t("Tham gia", "Admission")}
            <select name="joinPolicy" defaultValue={r?.joinPolicy}>
              <Options values={["INVITE_ONLY", "APPROVAL_REQUIRED", "OPEN"]} />
            </select>
          </label>
          <label>
            {t("Xếp hạng", "Leaderboard")}
            <select name="leaderboard" defaultValue={r?.leaderboard}>
              <Options values={["DISABLED", "ALWAYS", "AFTER_DEADLINE"]} />
            </select>
          </label>
          <label>
            {t("Sức chứa", "Capacity")}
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
        {t("Lưu", "Save")}
      </button>
      {a.feedback}
    </form>
  );
}

export function Settings({ room: r }: { room: Room }) {
  const t = useText(),
    navigate = useNavigate();
  const a = useAction(() => navigate(root));
  const path = root + "/" + r.id;
  const active = r.status === "ACTIVE";
  return (
    <>
      {editable(r) && <RoomForm room={r} />}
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
                  active ? t("Lưu trữ lớp?", "Archive classroom?") : undefined,
                )
              }
            >
              {active ? t("Lưu trữ", "Archive") : t("Khôi phục", "Restore")}
            </button>
            <button
              className="danger"
              disabled={a.busy}
              onClick={() =>
                a.run(
                  path,
                  undefined,
                  "DELETE",
                  t("Xóa lớp", "Delete classroom") + " " + r.name + "?",
                )
              }
            >
              {t("Xóa lớp", "Delete classroom")}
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
                  t("Rời lớp này?", "Leave this classroom?"),
                )
              }
            >
              {t("Rời lớp", "Leave classroom")}
            </button>
          )
        )}
        {a.feedback}
      </div>
    </>
  );
}

export function Members({ room: r }: { room: Room }) {
  const t = useText(),
    { user } = useAuth();
  const a = useAction();
  const path = root + "/" + r.id;
  const owner = r.myRole === "OWNER";
  return (
    <>
      {a.feedback}
      <List<Member> path={path + "/members"}>
        {(m) => {
          const url = path + "/members/" + m.userId;
          const banned = m.state === "BANNED";
          const can =
            editable(r) &&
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
                    <Options values={["STUDENT", "ASSISTANT", "TEACHER"]} />
                  </select>
                  <button
                    disabled={a.busy}
                    onClick={() =>
                      a.run(
                        path + "/transfer-ownership",
                        { userId: m.userId },
                        "POST",
                        t(
                          "Chuyển quyền chủ lớp cho ",
                          "Transfer ownership to ",
                        ) +
                          m.username +
                          "?",
                      )
                    }
                  >
                    {t("Chuyển quyền", "Transfer")}
                  </button>
                </>
              ) : (
                <span className="cr-tag">{t(banned ? "BANNED" : m.role)}</span>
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
                          t("Xóa khỏi lớp", "Remove") + " " + m.username + "?",
                        )
                      }
                    >
                      {t("Xóa", "Remove")}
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
                          : t("Cấm ", "Ban ") + m.username + "?",
                      )
                    }
                  >
                    {banned ? t("Gỡ cấm", "Unban") : t("Cấm", "Ban")}
                  </button>
                </>
              )}
            </div>
          );
        }}
      </List>
    </>
  );
}

export function Requests({ path }: { path: string }) {
  const t = useText(),
    a = useAction();
  return (
    <>
      {a.feedback}
      <List<{ id: number; username: string; createdAt: string }>
        path={path + "/join-requests"}
      >
        {(v) => (
          <div className="cr-line" key={v.id}>
            <strong className="grow">{v.username}</strong>
            {date(v.createdAt)}
            <button
              className="primary"
              disabled={a.busy}
              onClick={() =>
                a.run(path + "/join-requests/" + v.id + "/approve")
              }
            >
              {t("Duyệt", "Approve")}
            </button>
            <button
              disabled={a.busy}
              onClick={() => a.run(path + "/join-requests/" + v.id + "/reject")}
            >
              {t("Từ chối", "Reject")}
            </button>
          </div>
        )}
      </List>
    </>
  );
}

type Invite = {
  id: number;
  code: string;
  targetUserId: number;
  uses: number;
  maxUses: number;
  expiresAt: string;
  revoked: boolean;
};
export function Invites({ path }: { path: string }) {
  const t = useText(),
    [code, setCode] = useState("");
  const a = useAction<Invite | void>((v) => setCode(v?.code || ""));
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
            expiresAt: iso(String(d.get("expires"))),
          });
        }}
      >
        <div className="cr-fields">
          <label>
            {t("ID người nhận", "Recipient ID")}
            <input
              type="number"
              min={1}
              name="target"
              placeholder={t("Mã dùng chung", "Shared code")}
            />
          </label>
          <label>
            {t("Số lượt tối đa", "Use limit")}
            <input type="number" min={1} name="uses" placeholder="∞" />
          </label>
          <label>
            {t("Hết hạn", "Expires")}
            <input type="datetime-local" name="expires" />
          </label>
        </div>
        <button className="primary" disabled={a.busy}>
          {t("Tạo mã mời", "Create invite")}
        </button>{" "}
        <code>{code}</code>
        {a.feedback}
      </form>
      <List<Invite> path={url}>
        {(i) => (
          <div className="cr-line" key={i.id}>
            <strong className="grow">{i.code}</strong>
            {i.targetUserId && "#" + i.targetUserId} {i.uses}/{i.maxUses || "∞"}{" "}
            · {date(i.expiresAt)}
            {i.revoked ? (
              t("Đã thu hồi", "Revoked")
            ) : (
              <button
                disabled={a.busy}
                onClick={() =>
                  a.run(
                    url + "/" + i.id,
                    undefined,
                    "DELETE",
                    t("Thu hồi mã?", "Revoke invitation?"),
                  )
                }
              >
                {t("Thu hồi", "Revoke")}
              </button>
            )}
          </div>
        )}
      </List>
    </>
  );
}

export function Bank({ room: r }: { room: Room }) {
  const t = useText(),
    a = useAction();
  return (
    <>
      {editable(r) && (
        <Link className="cr-btn" to={"/admin/problems/new?classroomId=" + r.id}>
          {t("Tạo đề nội bộ", "Create class problem")}
        </Link>
      )}
      {a.feedback}
      <List<{ id: number; title: string; status: string; createdById: number }>
        path={root + "/" + r.id + "/problems"}
      >
        {(p) => (
          <div className="cr-line" key={p.id}>
            <strong className="grow">
              #{p.id} · {p.title}
            </strong>
            <span className="cr-tag">{t(p.status)}</span>
            {editable(r) && <ProblemActions problem={p} action={a} />}
          </div>
        )}
      </List>
    </>
  );
}
function ProblemActions({
  problem: p,
  action: a,
}: {
  problem: { id: number; status: string; createdById: number };
  action: ReturnType<typeof useAction<void>>;
}) {
  const t = useText();
  const draft = p.status === "DRAFT";
  const { user } = useAuth();
  return (
    <>
      {draft && (
        <Link to={"/admin/problems/" + p.id}>{t("Chỉnh sửa", "Edit")}</Link>
      )}
      <button
        disabled={a.busy}
        onClick={() =>
          a.run("/problems/" + p.id + (draft ? "/ready" : "/reopen-draft"))
        }
      >
        {draft
          ? t("Đánh dấu sẵn sàng", "Mark ready")
          : t("Về bản nháp", "Reopen draft")}
      </button>
      {!draft && p.createdById === user?.id && (
        <button
          disabled={a.busy}
          onClick={() => {
            const slug = window
              .prompt(
                t(
                  "Slug mới cho bản nháp kho chung",
                  "New slug for a public review draft",
                ),
              )
              ?.trim();
            if (slug) a.run("/problems/" + p.id + "/public-draft", { slug });
          }}
        >
          {t("Sao chép sang kho chung", "Copy to public drafts")}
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
            t("Xóa đề", "Delete problem") + " #" + p.id + "?",
          )
        }
      >
        {t("Xóa", "Delete")}
      </button>
    </>
  );
}
