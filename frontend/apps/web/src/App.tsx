import { BrowserRouter, Routes, Route, Navigate, useLocation } from "react-router-dom";

import { LoginPage } from "./pages/LoginPage";
import { RegisterPage } from "./pages/RegisterPage";
import { HomePage } from "./pages/HomePage";
import { ProfilePage } from "./pages/ProfilePage";
import { FriendsPage } from "./pages/FriendsPage";
import { SearchPage } from "./pages/SearchPage";
import { SettingsPage } from "./pages/SettingsPage";
import { PostDetailPage } from "./pages/PostDetailPage";
import { NotificationsPage } from "./pages/NotificationsPage";
import { WatchPage } from "./pages/WatchPage";
import { MarketplacePage } from "./pages/MarketplacePage";
import { GroupsPage } from "./pages/GroupsPage";
import { GamesPage } from "./pages/GamesPage";
import { RealtimeBridge } from "./components/notification/RealtimeBridge";

/** Trang chưa đăng nhập không mở WebSocket */
const PUBLIC_PATHS = ["/login", "/register"];

function RealtimeGate() {
  const { pathname } = useLocation();
  return PUBLIC_PATHS.includes(pathname) ? null : <RealtimeBridge />;
}

function App() {
  return (
    <BrowserRouter>
      <RealtimeGate />

      <Routes>
        {/* Chưa đăng nhập */}
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />

        {/* Mạng xã hội */}
        <Route path="/home" element={<HomePage />} />
        <Route path="/profile" element={<ProfilePage />} />
        <Route path="/profile/:userId" element={<ProfilePage />} />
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

        {/* Đường dẫn lạ → trang chủ */}
        <Route path="*" element={<Navigate to="/home" replace />} />
      </Routes>
    </BrowserRouter>
  );
}

export default App;