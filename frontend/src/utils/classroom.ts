import type { Classroom } from "../types/classroom";

export const classroomsPath = "/classrooms";
export const formatDate = (s: string) =>
  s ? new Date(s).toLocaleString() : "—";
export const toLocalDateTime = (s?: string) =>
  s
    ? new Date(Date.parse(s) - new Date(s).getTimezoneOffset() * 60000)
        .toISOString()
        .slice(0, 19)
    : "";
export const toIsoDate = (s: string) => (s ? new Date(s).toISOString() : null);
export const isClassroomManager = (r: Classroom) =>
  ["OWNER", "TEACHER"].includes(r.myRole || "");
export const canEditClassroom = (r: Classroom) =>
  isClassroomManager(r) && r.status === "ACTIVE";
export const languages = ["CPP", "JAVA", "PYTHON"];
