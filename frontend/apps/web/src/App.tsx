import { lazy, Suspense, type ComponentType } from "react";
import {
  BrowserRouter,
  Routes,
  Route,
  Navigate,
  useLocation,
} from "react-router-dom";

import { LoginPage } from "./pages/LoginPage";
import { HomePage } from "./pages/HomePage";
import { RealtimeBridge } from "./components/notification/RealtimeBridge";
import { Toaster } from "./components/ui/toast";
import { useApplyTheme } from "./theme";
import { ChatDock } from "./components/chat/ChatDock";
import { EmailVerificationBanner } from "./components/account/EmailVerification";

// ============================================================
// Tải trang theo nhu cầu: Login + Home nằm sẵn trong file chính (trang mở đầu tiên),
// các trang khác chỉ tải khi người dùng vào lần đầu.
// ============================================================

const RELOAD_FLAG = "chunk-reload";

/**
 * lazy() cho component export có tên. Sau mỗi lần deploy, file JS cũ bị xoá:
 * nếu tab đang mở từ bản cũ tải trang mới bị lỗi thì tự tải lại 1 lần để lấy bản mới.
 */
function lazyPage<K extends string>(
  load: () => Promise<Record<K, ComponentType>>,
  name: K,
) {
  return lazy(async () => {
    try {
      const mod = await load();
      sessionStorage.removeItem(RELOAD_FLAG);
      return { default: mod[name] };
    } catch (err) {
      if (!sessionStorage.getItem(RELOAD_FLAG)) {
        sessionStorage.setItem(RELOAD_FLAG, "1");
        window.location.reload();
        return new Promise<never>(() => {}); // chờ trang tải lại
      }
      throw err;
    }
  });
}

const RegisterPage = lazyPage(
  () => import("./pages/RegisterPage"),
  "RegisterPage",
);
const ProfilePage = lazyPage(
  () => import("./pages/ProfilePage"),
  "ProfilePage",
);
const FriendsPage = lazyPage(
  () => import("./pages/FriendsPage"),
  "FriendsPage",
);
const PostDetailPage = lazyPage(
  () => import("./pages/PostDetailPage"),
  "PostDetailPage",
);
const NotificationsPage = lazyPage(
  () => import("./pages/NotificationsPage"),
  "NotificationsPage",
);
const SearchPage = lazyPage(() => import("./pages/SearchPage"), "SearchPage");
const SettingsPage = lazyPage(
  () => import("./pages/SettingsPage"),
  "SettingsPage",
);
const WatchPage = lazyPage(() => import("./pages/WatchPage"), "WatchPage");
const MarketplacePage = lazyPage(
  () => import("./pages/MarketplacePage"),
  "MarketplacePage",
);
const GroupsPage = lazyPage(() => import("./pages/GroupsPage"), "GroupsPage");
const GamesPage = lazyPage(() => import("./pages/GamesPage"), "GamesPage");
const MessagesPage = lazyPage(() => import("./pages/MessagesPage"), "MessagesPage");
const SavedPostsPage = lazyPage(() => import("./pages/SavedPostsPage"), "SavedPostsPage");
const AdminLayout = lazyPage(() => import("./pages/admin/AdminLayout"), "AdminLayout");
const AdminOverviewPage = lazyPage(() => import("./pages/admin/AdminOverviewPage"), "AdminOverviewPage");
const AdminPerformancePage = lazyPage(() => import("./pages/admin/AdminPerformancePage"), "AdminPerformancePage");
const AdminReportsPage = lazyPage(() => import("./pages/admin/AdminReportsPage"), "AdminReportsPage");
const AdminAuditPage = lazyPage(() => import("./pages/admin/AdminAuditPage"), "AdminAuditPage");
const AdminUsersPage = lazyPage(() => import("./pages/admin/AdminUsersPage"), "AdminUsersPage");
const UsernameRedirectPage = lazyPage(() => import("./pages/UsernameRedirectPage"), "UsernameRedirectPage");
const ForgotPasswordPage = lazyPage(
  () => import("./pages/ForgotPasswordPage"),
  "ForgotPasswordPage",
);

/** Hiện trong lúc tải file của trang: thanh mảnh trên cùng, không che nội dung */
function PageLoading() {
  return (
    <div
      role="status"
      className="fixed inset-x-0 top-0 z-50 h-0.5 overflow-hidden bg-teal-100"
    >
      <span className="sr-only">Đang tải trang</span>
      <div className="h-full w-1/3 bg-teal-600 motion-safe:animate-[page-load_1s_ease-in-out_infinite]" />
    </div>
  );
}

/** Trang chưa đăng nhập không mở WebSocket */
const PUBLIC_PATHS = ["/login", "/register", "/forgot-password"];

function RealtimeGate() {
  const { pathname } = useLocation();
  const isPublic = PUBLIC_PATHS.includes(pathname);
  // Chế độ tối chỉ áp dụng sau khi đăng nhập (trang đăng nhập giữ màu thương hiệu)
  useApplyTheme(!isPublic);
  return isPublic ? null : (
    <>
      <EmailVerificationBanner />
      <RealtimeBridge />
      <ChatDock />
    </>
  );
}

function App() {
  return (
    <BrowserRouter>
      <RealtimeGate />
      <Toaster />

      <Suspense fallback={<PageLoading />}>
        <Routes>
          {/* Chưa đăng nhập */}
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/forgot-password" element={<ForgotPasswordPage />} />

          {/* Mạng xã hội */}
          <Route path="/home" element={<HomePage />} />
          <Route path="/profile" element={<ProfilePage />} />
          <Route path="/profile/:userId" element={<ProfilePage />} />
          <Route path="/u/:username" element={<UsernameRedirectPage />} />
          <Route path="/friends" element={<FriendsPage />} />
          <Route path="/friends/:tab" element={<FriendsPage />} />
          <Route path="/posts/:id" element={<PostDetailPage />} />
          <Route path="/notifications" element={<NotificationsPage />} />
          <Route path="/search" element={<SearchPage />} />
          <Route path="/settings" element={<SettingsPage />} />

          {/* Khu vực khác (dữ liệu mẫu) */}
          <Route path="/watch" element={<WatchPage />} />
          <Route path="/marketplace" element={<MarketplacePage />} />
          <Route path="/groups" element={<GroupsPage />} />
          <Route path="/games" element={<GamesPage />} />

          <Route path="/messages" element={<MessagesPage />} />
          <Route path="/messages/:conversationId" element={<MessagesPage />} />
          <Route path="/saved" element={<SavedPostsPage />} />
          <Route path="/admin" element={<AdminLayout />}>
            <Route index element={<AdminOverviewPage />} />
            <Route path="performance" element={<AdminPerformancePage />} />
            <Route path="reports" element={<AdminReportsPage />} />
            <Route path="users" element={<AdminUsersPage />} />
            <Route path="audit" element={<AdminAuditPage />} />
          </Route>

          {/* Đường dẫn lạ → trang chủ */}
          <Route path="*" element={<Navigate to="/home" replace />} />
        </Routes>
      </Suspense>
    </BrowserRouter>
  );
}

export default App;
