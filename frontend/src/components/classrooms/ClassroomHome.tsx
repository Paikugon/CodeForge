import { useState } from "react";
import { useTranslation } from "react-i18next";
import { Link, useLocation, useSearchParams } from "react-router-dom";
import { Plus, Search, ArrowRight, Users } from "lucide-react";
import { useAuth } from "../../context/AuthContext";
import type { Classroom } from "../../types/classroom";
import { classroomsPath } from "../../utils/classroom";
import { JoinClassroom } from "./JoinClassroom";
import { ClassroomModeration } from "./ClassroomModeration";
import { ClassroomForm } from "./ClassroomSettings";
import { ClassroomList, LoginLink, ClassroomCover } from "./ClassroomUi";

export function ClassroomHome() {
  const { t } = useTranslation("classroom");
  const { hasToken, user } = useAuth();
  const [params, set] = useSearchParams();
  const { hash } = useLocation();
  const invite =
    params.get("tab") === "join"
      ? new URLSearchParams(hash.slice(1)).get("invite")
      : null;

  const tab = hasToken ? params.get("tab") || "mine" : "browse";
  const [search, setSearch] = useState("");
  const path =
    tab === "mine"
      ? classroomsPath + "/me"
      : classroomsPath + "?search=" + encodeURIComponent(search);
  if (invite && !hasToken)
    return (
      <div className="cr-box">
        <h1>{t("invites.link")}</h1>
        <p>{t("invites.login")}</p>
        <LoginLink />
      </div>
    );
  return (
    <>
      <div className="cr-line">
        <h1>{t("home.classrooms")}</h1>
        {hasToken ? (
          <>
            <button onClick={() => set({ tab: "join" })}>
              {t("home.enterCode")}
            </button>
            <button className="primary" onClick={() => set({ tab: "create" })}>
              <Plus size={17} />
              {t("home.createClassroom")}
            </button>
          </>
        ) : (
          <LoginLink />
        )}
      </div>
      <nav>
        {hasToken && (
          <button aria-pressed={tab === "mine"} onClick={() => set({})}>
            {t("home.myClassrooms")}
          </button>
        )}
        <button
          aria-pressed={tab === "browse"}
          onClick={() => set({ tab: "browse" })}
        >
          {t("home.discover")}
        </button>
        {hasToken && (
          <button
            aria-pressed={tab === "join"}
            onClick={() => set({ tab: "join" })}
          >
            {t("home.invitations")}
          </button>
        )}
        {user?.role === "ADMIN" && (
          <button
            aria-pressed={tab === "moderate"}
            onClick={() => set({ tab: "moderate" })}
          >
            {t("home.moderation")}
          </button>
        )}
      </nav>
      {tab === "moderate" && user?.role === "ADMIN" ? (
        <ClassroomModeration />
      ) : tab === "create" ? (
        <ClassroomForm />
      ) : tab === "join" ? (
        <JoinClassroom key={invite} initialCode={invite ?? ""} />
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
                placeholder={t("home.searchPlaceholder")}
              />
              <button>
                <Search size={17} />
                {t("home.search")}
              </button>
            </form>
          )}
          <ClassroomList<Classroom>
            grid
            key={path}
            path={path}
            empty={
              tab === "mine"
                ? t("home.emptyClassrooms")
                : t("home.noClassroomsFound")
            }
          >
            {(r) => (
              <Link
                className="cr-card"
                key={r.id}
                to={classroomsPath + "/" + r.id}
              >
                <ClassroomCover room={r} />
                <div className="cr-body">
                  <small>
                    {t(`labels.${r.visibility}`, {
                      defaultValue: r.visibility,
                    })}{" "}
                    ·{" "}
                    {t(
                      `labels.${r.status === "ACTIVE" ? r.joinPolicy : r.status}`,
                      {
                        defaultValue:
                          r.status === "ACTIVE" ? r.joinPolicy : r.status,
                      },
                    )}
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
          </ClassroomList>
        </>
      )}
    </>
  );
}
