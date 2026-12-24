import NetInfo from "@react-native-community/netinfo";
import { AppState, Platform, type AppStateStatus } from "react-native";
import { focusManager, onlineManager } from "@tanstack/react-query";

// Mất mạng: React Query tạm dừng gọi API; có mạng lại thì tự tải lại dữ liệu
onlineManager.setEventListener((setOnline) =>
  NetInfo.addEventListener((state) => {
    // isInternetReachable = null khi chưa kiểm tra xong → coi như có mạng
    setOnline(state.isConnected !== false && state.isInternetReachable !== false);
  }),
);

// Mở lại app từ nền → tải lại dữ liệu cũ (giống chuyển tab trên web)
AppState.addEventListener("change", (status: AppStateStatus) => {
  if (Platform.OS !== "web") focusManager.setFocused(status === "active");
});