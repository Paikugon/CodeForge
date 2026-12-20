import { Trans, useTranslation } from "react-i18next";
import { Link, useParams, useLocation } from "react-router-dom";
import { useAuth } from "../../context/AuthContext";
import { classroomsPath } from "../../utils/classroom";
import { ClassroomHome } from "../../components/classrooms/ClassroomHome";
import { ClassroomDetailPage } from "./ClassroomDetailPage";
import "../../styles/pages/problem-detail.css";
import "../../styles/pages/classrooms.css";

export default function ClassroomsPage() {
  const { roomId, assignmentId } = useParams();
  const { user } = useAuth();
  const { pathname } = useLocation();
  const { t } = useTranslation("classroom");
  return (
    <section className="cr" key={pathname + "-" + user?.id}>
      {roomId ? (
        <>
          <Link className="cr-back" to={classroomsPath}>
            ← {t("common.classrooms")}
          </Link>
          {/^[1-9]\d*$/.test(roomId) &&
          (!assignmentId || /^[1-9]\d*$/.test(assignmentId)) ? (
            <ClassroomDetailPage
              path={classroomsPath + "/" + roomId}
              assignmentId={assignmentId}
            />
          ) : (
            <p role="alert">
              <Trans ns="classroom" i18nKey="errors.404" />
            </p>
          )}
        </>
      ) : (
        <ClassroomHome />
      )}
    </section>
  );
}
