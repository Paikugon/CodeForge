import { useTranslation } from "react-i18next";
import { ApiError } from "../../api/http";

export function ClassroomError({ error }: { error: Error }) {
  const { t } = useTranslation("classroom");
  if (!(error instanceof ApiError)) return t("errors.fallback");

  const path = error.payload?.path ?? "";
  const code = error.payload?.code ?? error.message;
  if (path.endsWith("/preview-by-code") || path.endsWith("/join-by-code")) {
    if (error.status === 404) return t("errors.invalidInvite");
    if (code === "CODE_CLASSROOM_FORBIDDEN") return t("errors.inviteForbidden");
  }
  if (error.payload?.fieldErrors?.expiresAt)
    return t("errors.futureExpiration");

  const keys = [`errors.${error.status}`, "errors.fallback"];
  if (/^CODE_[A-Z0-9_]+$/.test(code)) keys.unshift(`errors.${code}`);
  return t(keys);
}
