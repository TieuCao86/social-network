import { Redirect, Stack } from "expo-router";

import { useSessionStatus } from "../../auth/session";
import { NotificationSetup } from "../../notifications/NotificationSetup";

export default function AppLayout() {
  const status = useSessionStatus();

  if (status !== "signedIn") {
    return <Redirect href="/login" />;
  }

  return (
    <>
      <NotificationSetup />
      <Stack screenOptions={{ headerShown: false }}>
        <Stack.Screen name="(tabs)" />
        <Stack.Screen
          name="search"
          options={{ headerShown: true, title: "Tìm kiếm" }}
        />
        <Stack.Screen
          name="profile"
          options={{ headerShown: true, title: "Trang cá nhân" }}
        />
        <Stack.Screen
          name="user/[id]"
          options={{ headerShown: true, title: "" }}
        />
        <Stack.Screen
          name="edit-profile"
          options={{ headerShown: true, title: "Sửa hồ sơ" }}
        />
        <Stack.Screen
          name="create-post"
          options={{
            headerShown: true,
            title: "Tạo bài viết",
            presentation: "modal",
          }}
        />
        <Stack.Screen
          name="post/[id]"
          options={{ headerShown: true, title: "Bài viết" }}
        />
        <Stack.Screen
          name="friends"
          options={{ headerShown: true, title: "Bạn bè" }}
        />
        <Stack.Screen
          name="blocked"
          options={{ headerShown: true, title: "Danh sách chặn" }}
        />
      </Stack>
    </>
  );
}
