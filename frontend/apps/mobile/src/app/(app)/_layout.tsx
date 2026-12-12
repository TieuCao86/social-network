import { Redirect, Stack } from "expo-router";

import { useSessionStatus } from "../../auth/session";

/**
 * Nhóm màn cần đăng nhập. Khi token bị xoá (401 hoặc đăng xuất),
 * status = signedOut -> Redirect về /login.
 * Màn chi tiết (bài viết, profile người khác...) đặt cạnh (tabs) trong nhóm này.
 */
export default function AppLayout() {
  const status = useSessionStatus();

  if (status !== "signedIn") {
    return <Redirect href="/login" />;
  }

  return (
    <Stack screenOptions={{ headerShown: false }}>
      <Stack.Screen name="(tabs)" />
    </Stack>
  );
}
