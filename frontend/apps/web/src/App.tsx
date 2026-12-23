import { BrowserRouter, Routes, Route, Navigate } from "react-router-dom";

import { LoginPage } from "./pages/LoginPage";
import { HomePage } from "./pages/HomePage";
import { ProfilePage } from "./pages/ProfilePage";
import { SearchPage } from "./pages/SearchPage";
import { SettingsPage } from "./pages/SettingsPage";
import { PostDetailPage } from "./pages/PostDetailPage";
import { FriendsPage } from "./pages/FriendsPage";
import { useLocation } from "react-router-dom";
import { NotificationsPage } from "./pages/NotificationsPage";
import { RealtimeBridge } from "./components/notification/RealtimeBridge";
import { RegisterPage } from "./pages/RegisterPage";
import { WatchPage } from "./pages/WatchPage";
import { MarketplacePage } from "./pages/MarketplacePage";
import { GroupsPage } from "./pages/GroupsPage";
import { GamesPage } from "./pages/GamesPage";

function RealtimeGate() {
  const { pathname } = useLocation();
  return pathname === "/login" || pathname === "/register" ? null : (
    <RealtimeBridge />
  );
}

function App() {
  return (
    <BrowserRouter>
      <RealtimeGate />

      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/home" element={<HomePage />} />

        <Route path="/profile" element={<ProfilePage />} />
        <Route path="/profile/:userId" element={<ProfilePage />} />

        <Route path="/friends" element={<FriendsPage />} />
        <Route path="/friends/:tab" element={<FriendsPage />} />

        <Route path="/search" element={<SearchPage />} />
        <Route path="/settings" element={<SettingsPage />} />
        <Route path="/posts/:id" element={<PostDetailPage />} />

        <Route path="*" element={<Navigate to="/home" replace />} />

        <Route path="/notifications" element={<NotificationsPage />} />

        <Route path="/register" element={<RegisterPage />} />

        <Route path="/watch" element={<WatchPage />} />
        <Route path="/marketplace" element={<MarketplacePage />} />
        <Route path="/groups" element={<GroupsPage />} />
        <Route path="/games" element={<GamesPage />} />

        <Route path="*" element={<Navigate to="/home" replace />} />
      </Routes>
    </BrowserRouter>
  );
}

export default App;
