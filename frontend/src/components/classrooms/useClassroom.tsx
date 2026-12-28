import { useTranslation } from "react-i18next";
import { useQuery, useQueryClient, useMutation } from "@tanstack/react-query";
import { useAuth } from "../../context/AuthContext";
import { getClassroomData, sendClassroomRequest } from "../../api/classrooms";
import { ClassroomError } from "./ClassroomError";

export function useClassroomQuery<T>(
  path: string,
  poll?: (data: T) => boolean,
) {
  const { user } = useAuth();
  return useQuery({
    queryKey: ["classroom", user?.id, path],
    queryFn: ({ signal }) => getClassroomData<T>(path, signal),
    retry: false,
    refetchOnWindowFocus: poll ? "always" : true,
    refetchInterval: (q) =>
      q.state.data && poll?.(q.state.data) ? 4000 : false,
  });
}

export function useClassroomAction<T = void>(
  done?: (result: T) => void,
  onError?: () => void,
) {
  const client = useQueryClient();
  const { t } = useTranslation("classroom");
  const m = useMutation({
    mutationFn: ({
      path,
      body,
      method,
    }: {
      path: string;
      body: unknown;
      method: string;
    }) => sendClassroomRequest<T>(path, method, body),
    onError,
    onSuccess(result) {
      client.invalidateQueries({ queryKey: ["classroom"] });
      client.invalidateQueries({ queryKey: ["admin", "problem"] });
      done?.(result);
    },
  });
  return {
    busy: m.isPending,
    reset: m.reset,
    run: (path: string, body?: unknown, method = "POST", confirm?: string) => {
      if (!m.isPending && (!confirm || window.confirm(confirm)))
        m.mutate({ path, body, method });
    },
    feedback: m.error ? (
      <p role="alert">
        <ClassroomError error={m.error} />
      </p>
    ) : m.isSuccess ? (
      <p role="status">✓ {t("common.success")}</p>
    ) : null,
  };
}
