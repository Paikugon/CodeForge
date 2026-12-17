import { useState } from "react";
import {
  Link,
  useNavigate,
  useParams,
  useSearchParams,
  useLocation,
} from "react-router-dom";
import {
  GraduationCap,
  Plus,
  Search,
  ArrowRight,
  BookOpen,
  Users,
} from "lucide-react";
import { useAuth } from "../../context/AuthContext";
import {
  date,
  editable,
  manager,
  List,
  Loading,
  root,
  useAction,
  useData,
  useText,
  type Room,
  type Task,
} from "./shared";
import { Members, Requests, Invites, RoomForm, Settings, Bank } from "./Manage";
import { Assignment, TaskForm } from "./Assignment";
import { Grades, History } from "./Results";
import "./classrooms.css";

export default function Classrooms() {
  const { roomId, assignmentId } = useParams();
  const { user } = useAuth();
  const { pathname } = useLocation();
  const t = useText();
  return (
    <section className="cr" key={pathname + "-" + user?.id}>
      {roomId ? (
        <>
          <Link className="cr-back" to={root}>
            ← {t("Lớp học", "Classrooms")}
          </Link>
          {/^[1-9]\d*$/.test(roomId) &&
          (!assignmentId || /^[1-9]\d*$/.test(assignmentId)) ? (
            <Detail path={root + "/" + roomId} assignmentId={assignmentId} />
          ) : (
            <p>404</p>
          )}
        </>
      ) : (
        <Home />
      )}
    </section>
  );
}

function Home() {
  const t = useText();
  const { hasToken, user } = useAuth();
  const [params, set] = useSearchParams();
  const tab = hasToken ? params.get("tab") || "mine" : "browse";
  const [search, setSearch] = useState("");
  const path =
    tab === "mine"
      ? root + "/me"
      : root + "?search=" + encodeURIComponent(search);
  return (
    <>
      <div className="cr-line">
        <h1>{t("Lớp học", "Classrooms")}</h1>
        {hasToken ? (
          <>
            <button onClick={() => set({ tab: "join" })}>
              {t("Nhập mã", "Enter code")}
            </button>
            <button className="primary" onClick={() => set({ tab: "create" })}>
              <Plus size={17} />
              {t("Tạo lớp", "Create classroom")}
            </button>
          </>
        ) : (
          <Link className="cr-btn" state={{ from: root }} to="/login">
            {t("Đăng nhập để tham gia", "Sign in to join")}
          </Link>
        )}
      </div>
      <nav>
        {hasToken && (
          <button aria-pressed={tab === "mine"} onClick={() => set({})}>
            {t("Lớp của tôi", "My classrooms")}
          </button>
        )}
        <button
          aria-pressed={tab === "browse"}
          onClick={() => set({ tab: "browse" })}
        >
          {t("Khám phá", "Discover")}
        </button>
        {hasToken && (
          <button
            aria-pressed={tab === "join"}
            onClick={() => set({ tab: "join" })}
          >
            {t("Lời mời", "Invitations")}
          </button>
        )}
        {user?.role === "ADMIN" && (
          <button
            aria-pressed={tab === "moderate"}
            onClick={() => set({ tab: "moderate" })}
          >
            {t("Quản trị", "Moderation")}
          </button>
        )}
      </nav>
      {tab === "moderate" && user?.role === "ADMIN" ? (
        <Moderation />
      ) : tab === "create" ? (
        <RoomForm />
      ) : tab === "join" ? (
        <Join />
      ) : (
        <>
          {tab === "browse" && (
            <form
              className="cr-line"
              onSubmit={(e) => {
                e.preventDefault();
                setSearch(
                  String(new FormData(e.currentTarget).get("term")).trim(),
                );
              }}
            >
              <input
                className="grow"
                name="term"
                placeholder={t(
                  "Tìm lớp công khai theo tên",
                  "Find public classrooms by name",
                )}
              />
              <button>
                <Search size={17} />
                {t("Tìm kiếm", "Search")}
              </button>
            </form>
          )}
          <List<Room>
            grid
            key={path}
            path={path}
            empty={
              tab === "mine"
                ? t(
                    "Bạn chưa tham gia lớp nào. Khám phá lớp công khai hoặc nhập mã mời.",
                    "Discover public classrooms or enter an invitation code to join your first class.",
                  )
                : t("Không tìm thấy lớp", "No classrooms found")
            }
          >
            {(r) => (
              <Link className="cr-card" key={r.id} to={root + "/" + r.id}>
                <Cover room={r} />
                <div className="cr-body">
                  <small>
                    {t(r.visibility)} ·{" "}
                    {t(r.status === "ACTIVE" ? r.joinPolicy : r.status)}
                  </small>
                  <h2>{r.name}</h2>
                  <p>{r.description}</p>
                  <div className="cr-line">
                    <span className="grow">#{r.id}</span>
                    {r.capacity && (
                      <>
                        <Users size={15} />
                        {r.capacity}
                      </>
                    )}
                    <ArrowRight size={18} />
                  </div>
                </div>
              </Link>
            )}
          </List>
        </>
      )}
    </>
  );
}

function Cover({ room }: { room: Room }) {
  return (
    <div className={"cr-cover tone" + (room.id % 4)}>
      {room.coverUrl && (
        <img referrerPolicy="no-referrer" src={room.coverUrl} alt="" />
      )}
      <GraduationCap size={34} />
    </div>
  );
}
function Join({ path }: { path?: string }) {
  const t = useText(),
    navigate = useNavigate();
  const [preview, setPreview] = useState<Room>();
  const [code, setCode] = useState("");
  const [pending, setPending] = useState(false);
  const peek = useAction<Room>(setPreview);
  const join = useAction<{ classroomId: number; state: string }>((v) =>
    v.state === "PENDING"
      ? setPending(true)
      : navigate(root + "/" + v.classroomId),
  );
  const check = (value: string) => {
    setCode(value);
    setPreview(undefined);
    peek.run(root + "/preview-by-code", { code: value.trim() });
  };
  if (path)
    return (
      <>
        {pending ? (
          <p>{t("Đã gửi yêu cầu tham gia", "Join request sent")}</p>
        ) : (
          <button
            disabled={join.busy}
            className="primary"
            onClick={() => join.run(path + "/join")}
          >
            {t("Tham gia lớp", "Join classroom")}
          </button>
        )}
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
            setCode(e.target.value);
            setPreview(undefined);
          }}
          disabled={peek.busy}
          placeholder={t("Mã mời", "Invitation code")}
        />
        <button disabled={peek.busy}>{t("Xem trước", "Preview")}</button>
      </form>
      {preview ? (
        <div className="cr-box">
          <h2>{preview.name}</h2>
          <p>{preview.description}</p>
          <button
            className="primary"
            disabled={join.busy}
            onClick={() =>
              join.run(root + "/join-by-code", { code: code.trim() })
            }
          >
            {t("Tham gia lớp", "Join classroom")}
          </button>
        </div>
      ) : (
        peek.feedback
      )}
      {join.feedback}
      <h2>{t("Lời mời trực tiếp", "Direct invitations")}</h2>
      <List<{ id: number; classroomId: number; code: string }>
        path={root + "/me/invites"}
      >
        {(v) => (
          <div className="cr-line" key={v.id}>
            <strong className="grow">
              {t("Lớp", "Classroom")} #{v.classroomId}
            </strong>
            <button disabled={peek.busy} onClick={() => check(v.code)}>
              {t("Xem trước", "Preview")}
            </button>
          </div>
        )}
      </List>
    </>
  );
}

function Detail({
  path,
  assignmentId,
}: {
  path: string;
  assignmentId?: string;
}) {
  const t = useText(),
    { hasToken } = useAuth();
  const [params, set] = useSearchParams();
  const q = useData<Room>(path);
  const r = q.data;
  if (!r) return <Loading error={q.error} />;
  const staff = r.myRole !== "STUDENT";
  if (assignmentId && r.myRole)
    return <Assignment room={r} id={assignmentId} />;
  const tabs: Record<string, string> = {
    tasks: t("Bài tập", "Assignments"),
    members: t("Thành viên", "Members"),
    history: t("Bài nộp", "Submissions"),
  };
  if (staff) tabs.grades = t("Bảng điểm", "Grades");
  if (manager(r)) tabs.bank = t("Kho đề", "Problems");
  if (editable(r)) {
    tabs.requests = t("Xét duyệt", "Requests");
    tabs.invites = t("Mã mời", "Invites");
  }
  if (r.myRole === "OWNER") tabs.audit = t("Nhật ký", "Activity");
  tabs.settings = t("Cài đặt", "Settings");
  const tab = params.get("tab") || "tasks";
  return (
    <>
      <div className="cr-banner">
        <Cover room={r} />
        <div className="cr-body">
          <small>
            {t(r.visibility)} · {t(r.status)} {r.myRole && " · " + t(r.myRole)}
          </small>
          <h1>{r.name}</h1>
          <p>{r.description}</p>
        </div>
      </div>
      {!r.myRole ? (
        !hasToken ? (
          <Link to="/login" state={{ from: path }}>
            {t("Đăng nhập để tham gia", "Sign in to join")}
          </Link>
        ) : r.joinPolicy === "INVITE_ONLY" || r.visibility === "PRIVATE" ? (
          <Join />
        ) : (
          <Join path={path} />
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
                {editable(r) && (
                  <button
                    className="primary"
                    onClick={() => set({ tab: "new" })}
                  >
                    <Plus size={16} />
                    {t("Tạo bài tập", "New assignment")}
                  </button>
                )}
              </div>
              <List<Task> path={path + "/assignments"}>
                {(a) => (
                  <Link className="cr-line" key={a.id} to={path + "/" + a.id}>
                    <BookOpen size={20} />
                    <div className="grow">
                      <strong>{a.title}</strong>
                      <small>
                        {t("Hạn nộp", "Due")} · {date(a.dueAt)}
                      </small>
                    </div>
                    <span className="cr-tag">{t(a.status)}</span>
                    <ArrowRight size={17} />
                  </Link>
                )}
              </List>
            </>
          )}
          {tab === "new" && editable(r) && (
            <TaskForm room={r} cancel={() => set({})} />
          )}
          {tab === "members" && <Members room={r} />}
          {tab === "settings" && <Settings room={r} />}
          {tab === "requests" && editable(r) && <Requests path={path} />}
          {tab === "invites" && editable(r) && <Invites path={path} />}
          {tab === "bank" && manager(r) && <Bank room={r} />}
          {tab === "grades" && staff && <Grades path={path} />}
          {tab === "history" && <History room={r} />}
          {tab === "audit" && r.myRole === "OWNER" && (
            <List<{
              id: number;
              actorId: number;
              action: string;
              targetId: number;
              createdAt: string;
            }>
              path={path + "/audit-logs"}
            >
              {(e) => (
                <div key={e.id} className="cr-line">
                  <strong>#{e.actorId}</strong>
                  {e.action} {e.targetId && "#" + e.targetId}
                  <small>{date(e.createdAt)}</small>
                </div>
              )}
            </List>
          )}
        </>
      )}
    </>
  );
}

function Moderation() {
  const t = useText(),
    a = useAction();
  return (
    <form
      className="cr-box"
      onSubmit={(e) => {
        e.preventDefault();
        const data = new FormData(e.currentTarget);
        const id = data.get("id");
        const suspend = data.get("action") === "suspend";
        a.run(
          root + "/" + id + (suspend ? "/suspend" : "/unsuspend"),
          undefined,
          "POST",
          (suspend
            ? t("Đình chỉ lớp", "Suspend classroom")
            : t("Mở lại lớp", "Unsuspend classroom")) +
            " #" +
            id +
            "?",
        );
      }}
    >
      <label>
        {t("ID lớp học", "Classroom ID")}
        <input type="number" name="id" required min={1} />
      </label>
      <select name="action" aria-label={t("Thao tác", "Action")}>
        <option value="suspend">{t("Đình chỉ", "Suspend")}</option>
        <option value="unsuspend">{t("Mở lại", "Unsuspend")}</option>
      </select>
      <button disabled={a.busy}>{t("Áp dụng", "Apply")}</button>
      {a.feedback}
    </form>
  );
}
