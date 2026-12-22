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

function RealtimeGate() {
  const { pathname } = useLocation();
  return pathname === "/login" ? null : <RealtimeBridge />;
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
      </Routes>
    </BrowserRouter>
  );
}

export default App;
