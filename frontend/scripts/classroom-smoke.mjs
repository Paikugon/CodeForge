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
  await vite.ssrLoadModule("/src/i18n.ts");
  const { default: Page } = await vite.ssrLoadModule(
    "/src/pages/classrooms/Classrooms.tsx",
  );
  const { AuthProvider } = await vite.ssrLoadModule(
    "/src/context/AuthContext.tsx",
  );
  globalThis.window = { localStorage: globalThis.localStorage };
  const path = "/classrooms/1";
  function render(myRole, url, status = "OPEN") {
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
  assert.doesNotMatch(render("STUDENT", path + "/2"), /Chỉnh sửa|Bảng điểm/);
  assert.doesNotMatch(
    render("STUDENT", path + "/2", "SCHEDULED"),
    /Two numbers|Xếp hạng/,
  );
  console.log("Classroom role and scheduling smoke tests passed");
} finally {
  await vite.close();
}
