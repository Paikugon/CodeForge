import { apiRequest, ApiError, getAccessToken } from "./http";
import type { RunCodeRequest, RunCodeResponse } from "../types/run";

export function getClassroomData<T>(path: string, signal: AbortSignal) {
  return apiRequest<T>("/api" + path, { signal });
}

export function sendClassroomRequest<T>(
  path: string,
  method: string,
  body?: unknown,
) {
  return apiRequest<T>("/api" + path, { method, body: JSON.stringify(body) });
}

export function runAssignmentCode(path: string, request: RunCodeRequest) {
  return sendClassroomRequest<RunCodeResponse>(path + "/run", "POST", request);
}

export async function getGradeCsv(path: string) {
  const result = await fetch("/api" + path + "/grades.csv", {
    headers: { Authorization: "Bearer " + getAccessToken() },
  });
  if (!result.ok) throw new ApiError(result.status);
  return result.blob();
}
