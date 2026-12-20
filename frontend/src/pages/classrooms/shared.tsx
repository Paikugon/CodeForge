import { useState, type ReactNode } from "react";
import { useQuery, useQueryClient, useMutation } from "@tanstack/react-query";
import { useTranslation } from "react-i18next";
import { ChevronLeft, ChevronRight } from "lucide-react";
import { apiRequest } from "../../api/http";
import { useAuth } from "../../context/AuthContext";
import type { Page } from "../../types/page";

export type Room = {
  id: number;
  name: string;
  description: string;
  coverUrl: string;
  capacity: number;
  joinPolicy: string;
  visibility: string;
  leaderboard: string;
  status: string;
  myRole?: string;
};
export type Member = {
  userId: number;
  username: string;
  role: string;
  state: string;
};
export type Task = {
  id: number;
  classroomId: number;
  title: string;
  status: string;
  description: string;
  opensAt: string;
  dueAt: string;
  closesAt: string;
  allowLate: boolean;
  maxAttempts: number;
  languages: string[];
  recipientIds: number[];
  problems: { problemId: number; title: string; points: number }[];
  totalPoints: number;
};
export const root = "/classrooms";
export const date = (s: string) => (s ? new Date(s).toLocaleString() : "—");
export const time = (s?: string) =>
  s
    ? new Date(Date.parse(s) - new Date(s).getTimezoneOffset() * 60000)
        .toISOString()
        .slice(0, 19)
    : "";
export const iso = (s: string) => (s ? new Date(s).toISOString() : null);
export const manager = (r: Room) =>
  ["OWNER", "TEACHER"].includes(r.myRole || "");
export const editable = (r: Room) => manager(r) && r.status === "ACTIVE";
const labels: Record<string, string> = {
  PUBLIC: "Công khai",
  PRIVATE: "Riêng tư",
  UNLISTED: "Không niêm yết",
  ACTIVE: "Hoạt động",
  ARCHIVED: "Đã lưu trữ",
  INVITE_ONLY: "Chỉ qua lời mời",
  OPEN: "Đang mở",
  APPROVAL_REQUIRED: "Cần duyệt",
  DISABLED: "Tắt",
  ALWAYS: "Luôn hiện",
  AFTER_DEADLINE: "Sau hạn nộp",
  STUDENT: "Học viên",
  OWNER: "Chủ lớp",
  ASSISTANT: "Trợ giảng",
  TEACHER: "Giáo viên",
  BANNED: "Đã cấm",
  DRAFT: "Bản nháp",
  READY: "Sẵn sàng",
  SCHEDULED: "Đã lên lịch",
  LATE: "Nhận bài muộn",
  CLOSED: "Đã đóng",
  NOT_SUBMITTED: "Chưa nộp",
  ACCEPTED: "Đã giải",
  ATTEMPTED: "Đã thử",
  JUDGING: "Đang chấm",
  SYSTEM_ERROR: "Lỗi hệ thống",
};
export function useText() {
  const { i18n } = useTranslation();
  return (vi: string, en?: string) =>
    i18n.language === "vi"
      ? en
        ? vi
        : (labels[vi] ?? vi)
      : (en ?? vi.replaceAll("_", " ").toLowerCase());
}
export function useData<T>(path: string, poll?: (data: T) => boolean) {
  const { user } = useAuth();
  return useQuery({
    queryKey: ["classroom", user?.id, path],
    queryFn: ({ signal }) => apiRequest<T>("/api" + path, { signal }),
    retry: false,
    refetchInterval: (q) =>
      q.state.data && poll?.(q.state.data) ? 4000 : false,
  });
}
export function useAction<T = void>(
  done?: (result: T) => void,
  onError?: () => void,
) {
  const client = useQueryClient();
  const t = useText();
  const m = useMutation({
    mutationFn: ({
      path,
      body,
      method,
    }: {
      path: string;
      body: unknown;
      method: string;
    }) => apiRequest<T>("/api" + path, { method, body: JSON.stringify(body) }),
    onError,
    onSuccess(result) {
      client.invalidateQueries({ queryKey: ["classroom"] });
      client.invalidateQueries({ queryKey: ["admin", "problem"] });
      done?.(result);
    },
  });
  return {
    busy: m.isPending,
    run: (path: string, body?: unknown, method = "POST", confirm?: string) => {
      if (!m.isPending && (!confirm || window.confirm(confirm)))
        m.mutate({ path, body, method });
    },
    feedback: m.error ? (
      <p role="alert">{m.error.message}</p>
    ) : m.isSuccess ? (
      <p role="status">✓ {t("Thành công", "Success")}</p>
    ) : null,
  };
}
export function List<T>({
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
  const t = useText();
  const q = useData<Page<T>>(
    path + (path.includes("?") ? "&" : "?") + "size=12&page=" + page,
    poll ? (data) => data.content.some(poll) : undefined,
  );
  if (!q.data) return <Loading error={q.error} />;
  return (
    <>
      <div className={grid ? "cr-grid" : "cr-list"}>
        {q.data.content.map(children)}
      </div>
      {!q.data.content.length && (
        <div className="cr-empty">
          {empty || t("Chưa có dữ liệu", "Nothing here yet")}
        </div>
      )}
      {(page > 0 || q.data.totalPages > 1) && (
        <div className="cr-line">
          <button
            type="button"
            disabled={!page}
            aria-label={t("Trước", "Previous")}
            onClick={() => setPage(page - 1)}
          >
            <ChevronLeft />
          </button>
          {page + 1} / {q.data.totalPages}
          <button
            type="button"
            disabled={page + 1 >= q.data.totalPages}
            aria-label={t("Sau", "Next")}
            onClick={() => setPage(page + 1)}
          >
            <ChevronRight />
          </button>
        </div>
      )}
    </>
  );
}
export function Loading({ error }: { error: Error | null }) {
  const t = useText();
  return (
    <p role={error ? "alert" : "status"}>
      {error?.message || t("Đang tải…", "Loading…")}
    </p>
  );
}
export function Options({ values }: { values: string[] }) {
  const t = useText();
  return values.map((v) => (
    <option key={v} value={v}>
      {t(v)}
    </option>
  ));
}
