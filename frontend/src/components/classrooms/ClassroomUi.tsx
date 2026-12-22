import { useState, type ReactNode } from "react";
import { useTranslation } from "react-i18next";
import { Link, useLocation } from "react-router-dom";
import { GraduationCap, ChevronLeft, ChevronRight } from "lucide-react";
import type { Page } from "../../types/page";
import type { Classroom } from "../../types/classroom";
import { useClassroomQuery } from "./useClassroom";
import { ClassroomError } from "./ClassroomError";

export function ClassroomList<T>({
  path,
  children,
  grid = false,
  poll,
  empty,
}: {
  path: string;
  children: (item: T) => ReactNode;
  grid?: boolean;
  poll?: (item: T) => boolean;
  empty?: string;
}) {
  const [page, setPage] = useState(0);
  const { t } = useTranslation("classroom");
  const q = useClassroomQuery<Page<T>>(
    path + (path.includes("?") ? "&" : "?") + "size=12&page=" + page,
    poll ? (data) => data.content.some(poll) : undefined,
  );
  if (!q.data) return <ClassroomLoading error={q.error} />;
  return (
    <>
      <div className={grid ? "cr-grid" : "cr-list"}>
        {q.data.content.map(children)}
      </div>
      {!q.data.content.length && (
        <div className="cr-empty">{empty || t("common.nothingHereYet")}</div>
      )}
      {(page > 0 || q.data.totalPages > 1) && (
        <div className="cr-line">
          <button
            type="button"
            disabled={!page}
            aria-label={t("common.previous")}
            onClick={() => setPage(page - 1)}
          >
            <ChevronLeft />
          </button>
          {page + 1} / {q.data.totalPages}
          <button
            type="button"
            disabled={page + 1 >= q.data.totalPages}
            aria-label={t("common.next")}
            onClick={() => setPage(page + 1)}
          >
            <ChevronRight />
          </button>
        </div>
      )}
    </>
  );
}

export function ClassroomLoading({ error }: { error: Error | null }) {
  const { t } = useTranslation("classroom");
  return (
    <p role={error ? "alert" : "status"}>
      {error ? <ClassroomError error={error} /> : t("common.loading")}
    </p>
  );
}

export function ClassroomOptions({ values }: { values: string[] }) {
  const { t } = useTranslation("classroom");
  return values.map((v) => (
    <option key={v} value={v}>
      {t(`labels.${v}`, { defaultValue: v })}
    </option>
  ));
}

export function LoginLink() {
  const { pathname, search, hash } = useLocation();
  const { t } = useTranslation("classroom");
  return (
    <Link
      className="cr-btn"
      state={{ from: pathname + search + hash }}
      to="/login"
    >
      {t("common.signInToJoin")}
    </Link>
  );
}

export function ClassroomCover({ room }: { room: Classroom }) {
  return (
    <div className={"cr-cover tone" + (room.id % 4)}>
      {room.coverUrl && (
        <img referrerPolicy="no-referrer" src={room.coverUrl} alt="" />
      )}
      <GraduationCap size={34} />
    </div>
  );
}
