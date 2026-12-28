import type { Assignment } from "../types/classroom";

export function assignmentStatus(task: Assignment, now: number) {
  if (!["OPEN", "LATE", "SCHEDULED"].includes(task.status)) return task.status;
  if (now >= Date.parse(task.closesAt)) return "CLOSED";
  if (now >= Date.parse(task.dueAt)) return task.allowLate ? "LATE" : "CLOSED";
  if (task.status === "SCHEDULED" && now >= Date.parse(task.opensAt))
    return "OPEN";
  return task.status;
}
