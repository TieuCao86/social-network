import type { ComponentProps } from "react";
import {
  Alert,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from "react-native";
import { Feather } from "@expo/vector-icons";
import { router } from "expo-router";

import { profile } from "../../../api/client";
import { session } from "../../../auth/session";
import { AuthImage } from "../../../components/ui/AuthImage";
import { useAuth } from "../../../hooks/useAuth";
import { unregisterPush } from "../../../notifications/push";

type IconName = ComponentProps<typeof Feather>["name"];
const BRAND = "#0d9488";

const soon = (title: string) => () => Alert.alert(title, "Tính năng sắp có.");

export default function MenuScreen() {
  const { data: me } = profile.useMyProfile();
  const { useLogout } = useAuth();
  const logout = useLogout();

  const doLogout = async () => {
    try {
      await unregisterPush();
      await logout.mutateAsync((await session.getRefreshToken()) ?? undefined);
    } catch {
      // vẫn đăng xuất phía client
    } finally {
      await session.signOut();
    }
  };

  const confirmLogout = () =>
    Alert.alert("Đăng xuất", "Bạn có chắc muốn đăng xuất?", [
      { text: "Hủy", style: "cancel" },
      { text: "Đăng xuất", style: "destructive", onPress: doLogout },
    ]);

  const shortcuts: {
    icon: IconName;
    label: string;
    color: string;
    onPress: () => void;
  }[] = [
    {
      icon: "search",
      label: "Tìm kiếm",
      color: "#1877f2",
      onPress: () => router.push("/search"),
    },
    {
      icon: "user-plus",
      label: "Bạn bè",
      color: BRAND,
      onPress: () => router.push("/friends"),
    },
    {
      icon: "shopping-bag",
      label: "Mua sắm",
      color: "#e4572e",
      onPress: soon("Mua sắm"),
    },
    {
      icon: "play-circle",
      label: "Trò chơi",
      color: "#8b5cf6",
      onPress: soon("Trò chơi"),
    },
  ];

  const rows: { icon: IconName; label: string; onPress: () => void }[] = [
    {
      icon: "settings",
      label: "Cài đặt và quyền riêng tư",
      onPress: soon("Cài đặt"),
    },
    {
      icon: "slash",
      label: "Danh sách chặn",
      onPress: () => router.push("/blocked"),
    },
    {
      icon: "help-circle",
      label: "Trợ giúp và hỗ trợ",
      onPress: soon("Trợ giúp"),
    },
    {
      icon: "alert-circle",
      label: "Báo cáo sự cố",
      onPress: soon("Báo cáo sự cố"),
    },
    { icon: "moon", label: "Màn hình và trợ năng", onPress: soon("Màn hình") },
  ];

  return (
    <ScrollView style={s.screen} contentContainerStyle={s.content}>
      {/* Thẻ trang cá nhân */}
      <Pressable
        style={({ pressed }) => [s.card, s.meCard, pressed && s.pressed]}
        onPress={() => router.push("/profile")}
      >
        <AuthImage path={me?.avatarUrl} style={s.meAvatar} />
        <View style={{ flex: 1 }}>
          <Text style={s.meName}>
            {me?.fullName || me?.username || "Người dùng"}
          </Text>
          <Text style={s.meSub}>Xem trang cá nhân của bạn</Text>
        </View>
        <Feather name="chevron-right" size={20} color="#65676b" />
      </Pressable>

      {/* Lối tắt */}
      <Text style={s.section}>Lối tắt</Text>
      <View style={s.grid}>
        {shortcuts.map((it) => (
          <Pressable
            key={it.label}
            style={({ pressed }) => [s.card, s.tile, pressed && s.pressed]}
            onPress={it.onPress}
          >
            <Feather name={it.icon} size={24} color={it.color} />
            <Text style={s.tileText}>{it.label}</Text>
          </Pressable>
        ))}
      </View>

      {/* Mục như menu avatar trên web */}
      <View style={[s.card, { paddingVertical: 4 }]}>
        {rows.map((r) => (
          <Pressable
            key={r.label}
            style={({ pressed }) => [s.row, pressed && s.pressed]}
            onPress={r.onPress}
          >
            <View style={s.rowIcon}>
              <Feather name={r.icon} size={20} color="#050505" />
            </View>
            <Text style={s.rowText}>{r.label}</Text>
            <Feather name="chevron-right" size={18} color="#65676b" />
          </Pressable>
        ))}
      </View>

      <Pressable
        style={({ pressed }) => [s.logout, pressed && s.pressed]}
        onPress={confirmLogout}
        disabled={logout.isPending}
      >
        <Feather name="log-out" size={18} color="#050505" />
        <Text style={s.logoutText}>
          {logout.isPending ? "Đang đăng xuất…" : "Đăng xuất"}
        </Text>
      </Pressable>

      <Text style={s.legal}>
        Quyền riêng tư · Điều khoản · Quảng cáo · Cookie · Xem thêm
      </Text>
    </ScrollView>
  );
}

const s = StyleSheet.create({
  screen: { flex: 1, backgroundColor: "#f0f2f5" },
  content: { padding: 12, gap: 10, paddingBottom: 32 },
  card: {
    backgroundColor: "#fff",
    borderRadius: 12,
    shadowColor: "#000",
    shadowOpacity: 0.05,
    shadowRadius: 4,
    elevation: 1,
  },
  pressed: { opacity: 0.7 },
  meCard: { flexDirection: "row", alignItems: "center", gap: 12, padding: 12 },
  meAvatar: {
    width: 44,
    height: 44,
    borderRadius: 22,
    backgroundColor: "#e2e8f0",
  },
  meName: { fontSize: 17, fontWeight: "700", color: "#050505" },
  meSub: { fontSize: 13, color: "#65676b" },
  section: { fontSize: 15, fontWeight: "700", color: "#65676b", marginTop: 4 },
  grid: { flexDirection: "row", flexWrap: "wrap", gap: 10 },
  tile: { width: "48%", flexGrow: 1, padding: 14, gap: 8 },
  tileText: { fontSize: 15, fontWeight: "600", color: "#050505" },
  row: {
    flexDirection: "row",
    alignItems: "center",
    gap: 12,
    paddingHorizontal: 12,
    paddingVertical: 10,
  },
  rowIcon: {
    width: 36,
    height: 36,
    borderRadius: 18,
    backgroundColor: "#e4e6eb",
    alignItems: "center",
    justifyContent: "center",
  },
  rowText: { flex: 1, fontSize: 15, color: "#050505", fontWeight: "500" },
  logout: {
    flexDirection: "row",
    gap: 8,
    alignItems: "center",
    justifyContent: "center",
    backgroundColor: "#e4e6eb",
    borderRadius: 8,
    height: 42,
    marginTop: 4,
  },
  logoutText: { fontSize: 15, fontWeight: "700", color: "#050505" },
  legal: { fontSize: 11, color: "#8a8d91", textAlign: "center", marginTop: 8 },
});
