// Run from frontend with node scripts/classroom-smoke.mjs
import assert from "node:assert/strict";
import { createServer } from "vite";
import { createElement as h } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { MemoryRouter, Routes, Route } from "react-router-dom";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";

const vite = await createServer({
  configFile: false,
  server: { middlewareMode: true, ws: false, hmr: false, watch: null },
  appType: "custom",
  oxc: { jsx: { runtime: "automatic" } },
});
try {
  globalThis.localStorage = {
    getItem: (key) => (key === "codeforge.accessToken" ? "mock" : "vi"),
  };
  const { default: i18n } = await vite.ssrLoadModule("/src/i18n.ts");
  const { assignmentStatus } = await vite.ssrLoadModule(
    "/src/utils/assignmentStatus.ts",
  );
  const { toIsoDate, toLocalDateTime } = await vite.ssrLoadModule(
    "/src/utils/classroom.ts",
  );
  const due = Date.UTC(2030, 0, 1);
  const taskWindow = {
    status: "OPEN",
    dueAt: new Date(due).toISOString(),
    closesAt: new Date(due + 1000).toISOString(),
    allowLate: true,
  };
  assert.equal(assignmentStatus(taskWindow, due - 1), "OPEN");
  assert.equal(assignmentStatus(taskWindow, due), "LATE");
  assert.equal(assignmentStatus(taskWindow, due + 999), "LATE");
  assert.equal(assignmentStatus(taskWindow, due + 1000), "CLOSED");
  assert.equal(
    assignmentStatus({ ...taskWindow, allowLate: false }, due),
    "CLOSED",
  );
  assert.equal(
    assignmentStatus({ ...taskWindow, status: "CLOSED" }, due - 1),
    "CLOSED",
  );
  assert.equal(toLocalDateTime(taskWindow.dueAt), "2030-01-01T07:00:00");
  assert.equal(toIsoDate("2030-01-01T07:00"), taskWindow.dueAt);
  const vi = i18n.getResourceBundle("vi", "classroom");
  const en = i18n.getResourceBundle("en", "classroom");
  assert.deepEqual(Object.keys(vi).sort(), Object.keys(en).sort());
  for (const group of Object.keys(vi)) {
    assert.deepEqual(
      Object.keys(vi[group]).sort(),
      Object.keys(en[group]).sort(),
      group,
    );
  }
  const { default: Page } = await vite.ssrLoadModule(
    "/src/pages/classrooms/ClassroomsPage.tsx",
  );
  const { AuthProvider } = await vite.ssrLoadModule(
    "/src/context/AuthContext.tsx",
  );
  globalThis.window = { localStorage: globalThis.localStorage };
  const path = "/classrooms/1";
  function render(myRole, url, status = "OPEN", joinPending = false) {
    const client = new QueryClient();
    client.setQueryData(["auth", "me"], {
      id: 1,
      username: "test",
      role: "USER",
    });
    const put = (key, value) =>
      client.setQueryData(["classroom", 1, key], value);
    const room = {
      id: 1,
      myRole,
      joinPending,
      name: "Algorithms",
      status: "ACTIVE",
      visibility: "PUBLIC",
      joinPolicy: "OPEN",
      leaderboard: "ALWAYS",
    };
    put(path, room);
    const task = {
      id: 2,
      classroomId: 1,
      title: "Week 1",
      status,
      dueAt: status === "CLOSED" ? "2020-01-01T00:00:00Z" : null,
      problems: [{ problemId: 7, title: "Two numbers", points: 10 }],
      languages: [],
      totalPoints: 10,
    };
    put("/assignments/2", task);
    put(path + "/assignments?size=12&page=0", { content: [task] });
    put("/classrooms/me?size=12&page=0", { content: [room] });
    const html = renderToStaticMarkup(
      h(
        QueryClientProvider,
        { client },
        h(
          MemoryRouter,
          { initialEntries: [url] },
          h(
            AuthProvider,
            null,
            h(
              Routes,
              null,
              h(Route, {
                path: "/classrooms/:roomId?/:assignmentId?",
                element: h(Page),
              }),
            ),
          ),
        ),
      ),
    );
    client.clear();
    return html;
  }
  const { safeAccountReturnTo } = await vite.ssrLoadModule(
    "/src/utils/account.ts",
  );
  const destination = "/classrooms/1/2?tab=work#problem";
  assert.equal(safeAccountReturnTo(destination), destination);
  assert.equal(safeAccountReturnTo("//example.org/classrooms"), "/profile");
  assert.equal(safeAccountReturnTo("/classrooms-other"), "/profile");
  const pending = render(null, path, "OPEN", true);
  assert.match(pending, /đang chờ duyệt/);
  assert.doesNotMatch(pending, /Tham gia lớp/);
  assert.match(render("OWNER", path + "/2", "CLOSED"), /Hạn nộp mới/);
  assert.doesNotMatch(render("STUDENT", path + "/2", "CLOSED"), /Hạn nộp mới/);
  assert.match(render("OWNER", "/classrooms"), /Algorithms/);
  assert.match(render("OWNER", path), /Nhật ký/);
  assert.match(render("TEACHER", path), /Tạo bài tập/);
  assert.doesNotMatch(render("TEACHER", path), /Nhật ký/);
  assert.match(render("ASSISTANT", path), /Bảng điểm/);
  assert.doesNotMatch(render("ASSISTANT", path), /Tạo bài tập|Kho đề/);
  assert.match(render(null, path), /Tham gia lớp/);
  assert.match(render("OWNER", path + "?tab=new"), /Lưu bài tập/);
  assert.match(render("OWNER", path + "/2", "DRAFT"), /Công bố/);
  assert.match(render("STUDENT", path + "/2"), /Two numbers/);
  assert.doesNotMatch(render("STUDENT", path + "/2"), /Chỉnh sửa|Tải CSV/);
  assert.match(render("STUDENT", path + "/2"), /Bảng điểm/);
  assert.doesNotMatch(
    render("STUDENT", path + "/2", "SCHEDULED"),
    /Two numbers|Xếp hạng/,
  );
  const { AssignmentProblem } = await vite.ssrLoadModule(
    "/src/components/classrooms/AssignmentWorkspace.tsx",
  );
  const { ThemeProvider } = await vite.ssrLoadModule(
    "/src/context/ThemeContext.tsx",
  );
  const assignment = "/assignments/2";
  const problem = assignment + "/problems/7";
  const storage = new Map([
    ["codeforge.accessToken", "mock"],
    ["codeforge.draft/1" + problem + "/language", "python"],
    ["codeforge.draft/1" + problem + "/python", "print(42)"],
  ]);
  localStorage.getItem = (key) => storage.get(key) ?? null;
  function workspace(usedAttempts, open = true, studentId = 1) {
    const client = new QueryClient({
      defaultOptions: { queries: { staleTime: Infinity } },
    });
    client.setQueryData(["auth", "me"], {
      id: studentId,
      username: "test",
      role: "USER",
    });
    client.setQueryData(["classroom", studentId, problem], {
      id: 7,
      title: "Sum",
      description: "Add",
      difficulty: "EASY",
      testCases: [],
      tags: [],
    });
    client.setQueryData(["classroom", studentId, assignment + "/progress/me"], {
      problems: [
        { problemId: 8, usedAttempts: 0 },
        { problemId: 7, usedAttempts, pending: 0 },
      ],
    });
    const html = renderToStaticMarkup(
      h(
        QueryClientProvider,
        { client },
        h(
          AuthProvider,
          null,
          h(
            ThemeProvider,
            null,
            h(AssignmentProblem, {
              assignment,
              problemId: 7,
              studentId,
              open,
              now: Date.now(),
              offset: 0,
              task: { maxAttempts: 2, languages: ["CPP", "PYTHON"] },
            }),
          ),
        ),
      ),
    );
    client.clear();
    return html;
  }
  assert.match(workspace(1), /Còn 1\/2 lượt nộp/);
  function disabled(html, label) {
    const button = html
      .match(/<button[^>]*>(?:(?!<\/button>)[\s\S])*?<\/button>/g)
      .find((x) => x.includes(label));
    assert.ok(button, label);
    return button.includes('disabled=""');
  }
  assert.equal(disabled(workspace(1), "Nộp bài"), false);
  assert.equal(disabled(workspace(2), "Nộp bài"), true);
  assert.equal(disabled(workspace(2), "Chạy thử"), false);
  assert.equal(disabled(workspace(0, true, 2), "Chạy thử"), true);
  assert.equal(disabled(workspace(1, false), "Chạy thử"), true);
  assert.equal(disabled(workspace(1, false), "Nộp bài"), true);
  const { ClassroomError } = await vite.ssrLoadModule(
    "/src/components/classrooms/ClassroomError.tsx",
  );
  const { ApiError } = await vite.ssrLoadModule("/src/api/http.ts");
  const message = (status, payload) =>
    renderToStaticMarkup(
      h(ClassroomError, { error: new ApiError(status, payload) }),
    );
  assert.equal(
    message(403, { message: "CODE_CLASSROOM_INVITE_REVOKED" }),
    "Mã mời đã bị thu hồi.",
  );
  assert.match(render(null, "/classrooms/invalid"), /Không tìm thấy dữ liệu/);
  globalThis.document = { documentElement: {} };
  localStorage.setItem = () => {};
  await i18n.changeLanguage("en");
  assert.equal(
    message(403, { code: "CODE_CLASSROOM_INVITE_REVOKED" }),
    "Invitation revoked.",
  );
  assert.equal(
    message(404, { path: "/api/classrooms/preview-by-code" }),
    "Invalid code or classroom unavailable.",
  );
  assert.equal(
    message(409, { message: "CODE_UNKNOWN" }),
    "Data changed. Refresh the page.",
  );
  assert.equal(
    message(500),
    "Could not complete the request. Try again later.",
  );
  assert.match(render(null, "/classrooms/invalid"), /Resource unavailable/);
  assert.match(workspace(1), /1\/2 submissions left/);
  assert.match(render("OWNER", path + "?tab=new"), /Save assignment/);
  assert.match(render(null, path, "OPEN", true), /Join request pending/);
  console.log("Classroom role, scheduling and workspace smoke tests passed");
} finally {
  await vite.close();
}
