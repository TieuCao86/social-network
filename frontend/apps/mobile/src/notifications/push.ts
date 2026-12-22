import { Platform } from "react-native";
import Constants from "expo-constants";
import * as Device from "expo-device";
import * as Notifications from "expo-notifications";

import { notification } from "../api/client";
import { tokenStorage } from "../api/tokenStorage";

const PUSH_TOKEN_KEY = "push_token";

// App đang mở vẫn hiện banner
Notifications.setNotificationHandler({
  handleNotification: async () => ({
    shouldShowBanner: true,
    shouldShowList: true,
    shouldPlaySound: true,
    shouldSetBadge: false,
  }),
});

/**
 * Xin quyền, lấy Expo push token, gửi lên server.
 * Trả null khi không dùng được: máy ảo, Expo Go Android, từ chối quyền, thiếu EAS projectId.
 */
export async function registerForPush(): Promise<string | null> {
  if (!Device.isDevice || (Platform.OS !== "ios" && Platform.OS !== "android")) return null;

  if (Platform.OS === "android") {
    await Notifications.setNotificationChannelAsync("default", {
      name: "Mặc định",
      importance: Notifications.AndroidImportance.HIGH,
    });
  }

  let granted = (await Notifications.getPermissionsAsync()).granted;
  if (!granted) granted = (await Notifications.requestPermissionsAsync()).granted;
  if (!granted) return null;

  const projectId = Constants.expoConfig?.extra?.eas?.projectId ?? Constants.easConfig?.projectId;
  if (!projectId) {
    console.warn("Thiếu EAS projectId: chạy `npx eas init` để bật push.");
    return null;
  }

  try {
    const { data: token } = await Notifications.getExpoPushTokenAsync({ projectId });
    await notification.service.registerPushToken(token, Platform.OS);
    await tokenStorage.setItem(PUSH_TOKEN_KEY, token);
    return token;
  } catch (e) {
    console.warn("Không lấy được push token:", e);
    return null;
  }
}

/** Gọi TRƯỚC khi đăng xuất (lúc access token còn dùng được) */
export async function unregisterPush(): Promise<void> {
  const token = await tokenStorage.getItem(PUSH_TOKEN_KEY);
  if (!token) return;
  try {
    await notification.service.unregisterPushToken(token);
  } catch {
    // bỏ qua: server sẽ tự xoá token chết khi Expo báo DeviceNotRegistered
  }
  await tokenStorage.deleteItem(PUSH_TOKEN_KEY);
}