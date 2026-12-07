# Chạy frontend CodeForge

Tiếng Việt | [English](README.en.md)

Dùng Node.js 22 từ 22.12 trở lên, hoặc Node.js 24 trở lên. Khởi động [backend](../backend/README.md), sau đó chạy từ thư mục gốc.

```bash
cd frontend
npm ci
npm run dev
```

Mở URL Vite in ra, thường là `http://localhost:5173`. Proxy dev chuyển `/api` đến `http://localhost:8081`. Nếu backend chạy ở địa chỉ khác, đặt `API_PROXY_TARGET` trước khi khởi động Vite.

Chạy `npm run build` để tạo `dist/`. Khi triển khai, cấu hình host chuyển `/api` đến Spring Boot và trả `index.html` cho các route frontend như `/problems/1`.
