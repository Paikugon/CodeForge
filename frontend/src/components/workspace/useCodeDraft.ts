import { useState } from "react";
import type { Language } from "../CodeEditor";

export function useCodeDraft(prefix: string, options: Language[]) {
  const [draft, setDraft] = useState(() => {
    try {
      const saved = localStorage.getItem(prefix + "language");
      return {
        language: options.find((l) => l === saved) ?? options[0],
        code: Object.fromEntries(
          options.map((l) => [l, localStorage.getItem(prefix + l) ?? ""]),
        ) as Record<string, string>,
        failed: false,
      };
    } catch {
      return {
        language: options[0],
        code: {} as Record<string, string>,
        failed: true,
      };
    }
  });
  function update(language: Language, value?: string) {
    let failed = false;
    try {
      if (value !== undefined) localStorage.setItem(prefix + language, value);
      localStorage.setItem(prefix + "language", language);
    } catch {
      failed = true;
    }
    setDraft((prev) => ({
      language,
      failed,
      code:
        value === undefined ? prev.code : { ...prev.code, [language]: value },
    }));
  }
  return {
    language: draft.language,
    sourceCode: draft.code[draft.language] ?? "",
    failed: draft.failed,
    update,
  };
}
