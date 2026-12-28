import i18n from "../i18n";
import type { Classroom } from "../types/classroom";

export const classroomsPath = "/classrooms";
export const formatDate = (s: string) =>
  s
    ? new Date(s).toLocaleString(i18n.language, {
        timeZone: "Asia/Ho_Chi_Minh",
        timeZoneName: "short",
      })
    : "—";
export const toLocalDateTime = (s?: string) =>
  s ? new Date(Date.parse(s) + 7 * 3600000).toISOString().slice(0, 19) : "";
export const toIsoDate = (s: string) =>
  s ? new Date(s + "+07:00").toISOString() : null;
export const isClassroomManager = (r: Classroom) =>
  ["OWNER", "TEACHER"].includes(r.myRole || "");
export const canEditClassroom = (r: Classroom) =>
  isClassroomManager(r) && r.status === "ACTIVE";
export const languages = ["CPP", "JAVA", "PYTHON"];
