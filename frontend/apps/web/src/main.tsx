import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import * as Sentry from "@sentry/react";
import { QueryProvider } from "@social/shared";
import App from "./App";
import "./index.css";

// Chỉ bật khi có DSN (bản deploy); chạy ở máy thì không gửi gì.
// Mặc định Sentry không gửi IP/cookie của người dùng.
if (import.meta.env.VITE_SENTRY_DSN) {
  Sentry.init({
    dsn: import.meta.env.VITE_SENTRY_DSN,
    environment: import.meta.env.MODE,
    tracesSampleRate: 0,
  });
}

function CrashScreen() {
  return (
    <div className="min-h-screen flex flex-col items-center justify-center gap-3 p-6 text-center">
      <p className="text-lg font-semibold text-gray-900">Trang gặp lỗi khi hiển thị</p>
      <button
        type="button"
        onClick={() => window.location.reload()}
        className="rounded-md bg-teal-600 px-4 py-2 text-sm font-semibold text-white hover:bg-teal-700"
      >
        Tải lại trang
      </button>
    </div>
  );
}

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <Sentry.ErrorBoundary fallback={<CrashScreen />}>
      <QueryProvider>
        <App />
      </QueryProvider>
    </Sentry.ErrorBoundary>
  </StrictMode>,
);