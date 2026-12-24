import { useEffect, useRef, useState, useSyncExternalStore } from "react";
import { StyleSheet, Text, View } from "react-native";
import { Feather } from "@expo/vector-icons";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { onlineManager } from "@tanstack/react-query";

const subscribe = (cb: () => void) => onlineManager.subscribe(cb);
const getOnline = () => onlineManager.isOnline();

/** Thanh báo mất mạng ở đầu màn hình; có mạng lại thì báo "Đã kết nối lại" 2 giây rồi ẩn */
export function OfflineBanner() {
  const online = useSyncExternalStore(subscribe, getOnline);
  const insets = useSafeAreaInsets();
  const [showReconnected, setShowReconnected] = useState(false);
  const wasOffline = useRef(false);

  useEffect(() => {
    if (!online) {
      wasOffline.current = true;
      setShowReconnected(false);
      return;
    }
    if (wasOffline.current) {
      wasOffline.current = false;
      setShowReconnected(true);
      const t = setTimeout(() => setShowReconnected(false), 2000);
      return () => clearTimeout(t);
    }
  }, [online]);

  if (online && !showReconnected) return null;

  return (
    <View
      pointerEvents="none"
      accessibilityLiveRegion="polite"
      style={[s.bar, { paddingTop: insets.top + 6 }, online ? s.ok : s.off]}
    >
      <Feather name={online ? "wifi" : "wifi-off"} size={16} color="#fff" />
      <Text style={s.text}>{online ? "Đã kết nối lại" : "Không có kết nối mạng. Đang chờ kết nối..."}</Text>
    </View>
  );
}

const s = StyleSheet.create({
  bar: {
    position: "absolute",
    top: 0,
    left: 0,
    right: 0,
    zIndex: 100,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
    paddingBottom: 8,
  },
  off: { backgroundColor: "#1f2937" },
  ok: { backgroundColor: "#0d9488" },
  text: { color: "#fff", fontSize: 14, fontWeight: "600" },
});