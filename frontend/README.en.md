# Run the CodeForge frontend

[Tiếng Việt](README.md) | English

Use Node.js 22.12 or later in the 22.x series, or Node.js 24 or later. Start the [backend](../backend/README.en.md), then run from the repository root.

```bash
cd frontend
npm ci
npm run dev
```

Open the URL printed by Vite, usually `http://localhost:5173`. The development proxy forwards `/api` to `http://localhost:8081`. Set `API_PROXY_TARGET` before starting Vite if the backend runs elsewhere.

Run `npm run build` to create `dist/`. When deploying, configure the host to forward `/api` to Spring Boot and serve `index.html` for frontend routes such as `/problems/1`.
