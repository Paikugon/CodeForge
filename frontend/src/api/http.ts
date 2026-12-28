export const PASSWORD_CHANGE_REQUIRED_EVENT =
  "codeforge:password-change-required";

export type ApiErrorPayload = {
  timestamp?: string;
  status?: number;
  error?: string;
  message?: string;
  path?: string;
  fieldErrors?: Record<string, string>;
  code?: string;
};

export class ApiError extends Error {
  readonly status: number;
  readonly payload?: ApiErrorPayload;
  readonly retryAfterSeconds?: number;

  constructor(
    status: number,
    payload?: ApiErrorPayload,
    retryAfterSeconds?: number,
  ) {
    super(payload?.message || payload?.error || `HTTP ${status}`);
    this.name = "ApiError";
    this.status = status;
    this.payload = payload;
    this.retryAfterSeconds = retryAfterSeconds;
  }
}

type ApiRequestInit = RequestInit & {
  token?: string | null;
};

export function getAccessToken(): string | null {
  if (typeof window === "undefined") {
    return null;
  }

  return window.localStorage.getItem("codeforge.accessToken");
}

export function setAccessToken(token: string): void {
  window.localStorage.setItem("codeforge.accessToken", token);
}

export function clearAccessToken(): void {
  window.localStorage.removeItem("codeforge.accessToken");
}

export function createQuery(
  params: Record<string, string | number | boolean | undefined>,
): string {
  const query = new URLSearchParams();

  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined) {
      query.set(key, String(value));
    }
  }

  const value = query.toString();
  return value ? `?${value}` : "";
}

export async function apiRequest<T>(
  path: string,
  { token, headers, ...init }: ApiRequestInit = {},
): Promise<T> {
  const requestHeaders = new Headers(headers);
  const accessToken = token === undefined ? getAccessToken() : token;

  if (accessToken) {
    requestHeaders.set("Authorization", `Bearer ${accessToken}`);
  }

  if (
    init.body &&
    !(init.body instanceof FormData) &&
    !requestHeaders.has("Content-Type")
  ) {
    requestHeaders.set("Content-Type", "application/json");
  }

  const response = await fetch(path, {
    ...init,
    headers: requestHeaders,
  });

  if (!response.ok) {
    let payload: ApiErrorPayload | undefined;

    try {
      payload = (await response.json()) as ApiErrorPayload;
    } catch {
      payload = undefined;
    }

    const code = payload?.code ?? payload?.message;
    if (
      accessToken &&
      accessToken === getAccessToken() &&
      !init.signal?.aborted
    ) {
      if (
        code === "CODE_ACCOUNT_DISABLED" ||
        (response.status === 401 && code === "CODE_AUTHENTICATION_REQUIRED")
      ) {
        window.dispatchEvent(
          new CustomEvent("codeforge:session-ended", { detail: code }),
        );
      } else if (
        response.status === 403 &&
        code !== "CODE_PASSWORD_CHANGE_REQUIRED" &&
        /^\/api\/users(?:\?|$|\/\d+)/.test(path)
      ) {
        window.dispatchEvent(new Event("codeforge:users-forbidden"));
      }
    }

    if (
      response.status === 403 &&
      code === "CODE_PASSWORD_CHANGE_REQUIRED" &&
      typeof window !== "undefined" &&
      accessToken &&
      accessToken === getAccessToken()
    ) {
      window.dispatchEvent(
        new CustomEvent(PASSWORD_CHANGE_REQUIRED_EVENT, {
          detail: accessToken,
        }),
      );
    }

    const retryAfter = Number(response.headers.get("Retry-After"));
    throw new ApiError(
      response.status,
      payload,
      Number.isSafeInteger(retryAfter) && retryAfter > 0
        ? retryAfter
        : undefined,
    );
  }

  if (response.status === 204) {
    return undefined as T;
  }

  return (await response.json()) as T;
}
