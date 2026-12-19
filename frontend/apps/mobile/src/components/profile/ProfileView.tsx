import { useState, type ComponentProps, type ReactNode } from "react";
import {
  ActivityIndicator,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from "react-native";
import { Feather } from "@expo/vector-icons";
import { router } from "expo-router";
import type { ProfileResponse } from "@social/shared";

import { AuthImage } from "../ui/AuthImage";
import { Avatar } from "../ui/Avatar";

const BRAND = "#0d9488";

type IconName = ComponentProps<typeof Feather>["name"];

type Props = {
  data?: ProfileResponse;
  isLoading: boolean;
  /** Hàng nút khi xem người khác (RelationshipActions) */
  actions?: ReactNode;
  /** Danh sách bài viết cho tab "Bài viết" (làm sau) */
  posts?: ReactNode;
  footer?: ReactNode;
  refreshing?: boolean;
  onRefresh?: () => void;
};

const TABS = ["Bài viết", "Giới thiệu", "Bạn bè", "Ảnh"] as const;
type Tab = (typeof TABS)[number];

/** 2300000 → "2,3 Tr", 15400 → "15,4 N" */
function compact(n: number) {
  if (n >= 1_000_000)
    return `${(n / 1_000_000).toFixed(1).replace(".", ",").replace(",0", "")} Tr`;
  if (n >= 10_000)
    return `${(n / 1_000).toFixed(1).replace(".", ",").replace(",0", "")} N`;
  return n.toLocaleString("vi-VN");
}

function InfoRow({
  icon,
  children,
  onPress,
}: {
  icon: IconName;
  children: ReactNode;
  onPress?: () => void;
}) {
  return (
    <Pressable style={s.infoRow} onPress={onPress} disabled={!onPress}>
      <Feather name={icon} size={20} color="#65676b" style={s.infoIcon} />
      <Text style={s.infoText}>{children}</Text>
    </Pressable>
  );
}

function SquareButton({
  icon,
  onPress,
}: {
  icon: IconName;
  onPress: () => void;
}) {
  return (
    <Pressable
      style={({ pressed }) => [s.square, pressed && s.pressed]}
      onPress={onPress}
    >
      <Feather name={icon} size={18} color="#050505" />
    </Pressable>
  );
}

export function ProfileView({
  data,
  isLoading,
  actions,
  posts,
  footer,
  refreshing = false,
  onRefresh,
}: Props) {
  // Hook phải đặt trước mọi return sớm
  const [tab, setTab] = useState<Tab>("Bài viết");

  if (isLoading)
    return <ActivityIndicator style={{ marginTop: 40 }} color={BRAND} />;
  if (!data) return <Text style={s.empty}>Không tìm thấy người dùng</Text>;

  const goEdit = () => router.push("/edit-profile");
  const birth = data.birthDate
    ? new Date(data.birthDate).toLocaleDateString("vi-VN")
    : null;

  return (
    <ScrollView
      style={s.screen}
      refreshControl={
        onRefresh ? (
          <RefreshControl
            refreshing={refreshing}
            onRefresh={onRefresh}
            tintColor={BRAND}
          />
        ) : undefined
      }
    >
      {/* ===== Card đầu trang ===== */}
      <View style={s.card}>
        {/* Ảnh bìa */}
        <View>
          <AuthImage path={data.coverUrl} style={s.cover} />
          {data.self && (
            <Pressable style={s.coverEdit} onPress={goEdit}>
              <Feather name="camera" size={16} color="#050505" />
            </Pressable>
          )}
        </View>

        {/* Avatar */}
        <View style={s.avatarWrap}>
          <View style={s.avatarRing}>
            <Avatar
              path={data.avatarUrl}
              name={data.fullName || data.username}
              size={AVATAR - 4}
            />
          </View>
          {data.self && (
            <Pressable style={s.avatarEdit} onPress={goEdit}>
              <Feather name="camera" size={16} color="#050505" />
            </Pressable>
          )}
        </View>

        {/* Tên + bio */}
        <Text style={s.name}>{data.fullName || data.username}</Text>
        <Text style={s.username}>@{data.username}</Text>
        {!!data.bio && <Text style={s.bio}>{data.bio}</Text>}

        {/* Hàng nút */}
        <View style={s.actions}>
          {data.self ? (
            <>
              <Pressable
                style={({ pressed }) => [s.primary, pressed && s.pressed]}
                onPress={goEdit}
              >
                <Feather name="edit-2" size={16} color="#fff" />
                <Text style={s.primaryText}>Chỉnh sửa trang cá nhân</Text>
              </Pressable>
              <SquareButton
                icon="more-horizontal"
                onPress={() => router.push("/settings" as never)}
              />
            </>
          ) : (
            actions
          )}
        </View>

        {/* Thông tin nhanh */}
        <View style={s.info}>
          <InfoRow icon="users">
            <Text style={s.bold}>{compact(data.friendCount)}</Text> bạn bè
          </InfoRow>
          <InfoRow icon="rss">
            <Text style={s.bold}>{compact(data.followerCount)}</Text> người theo
            dõi · <Text style={s.bold}>{compact(data.followingCount)}</Text>{" "}
            đang theo dõi
          </InfoRow>
          {!!data.location && (
            <InfoRow icon="map-pin">
              Sống tại <Text style={s.bold}>{data.location}</Text>
            </InfoRow>
          )}
          <InfoRow icon="more-horizontal" onPress={() => setTab("Giới thiệu")}>
            Xem thông tin giới thiệu của{" "}
            {data.self ? "bạn" : data.fullName || data.username}
          </InfoRow>
        </View>
      </View>

      {/* ===== Thanh tab ===== */}
      <ScrollView
        horizontal
        showsHorizontalScrollIndicator={false}
        style={s.tabs}
        contentContainerStyle={s.tabsContent}
      >
        {TABS.map((t) => (
          <Pressable
            key={t}
            onPress={() => setTab(t)}
            style={[s.tab, tab === t && s.tabActive]}
          >
            <Text style={[s.tabText, tab === t && s.tabTextActive]}>
              {t}
              {t === "Bài viết" ? ` · ${data.postCount}` : ""}
            </Text>
          </Pressable>
        ))}
      </ScrollView>

      {/* ===== Nội dung tab ===== */}
      <View style={s.card}>
        {tab === "Bài viết" &&
          (posts ?? (
            <Text style={s.placeholder}>
              {data.postCount === 0
                ? "Chưa có bài viết nào."
                : "Danh sách bài viết sẽ hiện ở đây."}
            </Text>
          ))}

        {tab === "Giới thiệu" && (
          <View style={{ gap: 4 }}>
            {!!data.bio && <InfoRow icon="info">{data.bio}</InfoRow>}
            {!!data.location && (
              <InfoRow icon="map-pin">
                Sống tại <Text style={s.bold}>{data.location}</Text>
              </InfoRow>
            )}
            {!!data.website && (
              <InfoRow icon="link">
                <Text style={s.link}>{data.website}</Text>
              </InfoRow>
            )}
            {!!birth && <InfoRow icon="gift">Sinh ngày {birth}</InfoRow>}
            {!data.bio && !data.location && !data.website && !birth && (
              <Text style={s.placeholder}>Chưa có thông tin giới thiệu.</Text>
            )}
          </View>
        )}

        {(tab === "Bạn bè" || tab === "Ảnh") && (
          <Text style={s.placeholder}>Sắp có.</Text>
        )}
      </View>

      {footer && <View style={s.footer}>{footer}</View>}
    </ScrollView>
  );
}

const AVATAR = 150;

const s = StyleSheet.create({
  screen: { flex: 1, backgroundColor: "#f0f2f5" },
  empty: { textAlign: "center", marginTop: 40, color: "#65676b" },

  card: {
    backgroundColor: "#fff",
    paddingHorizontal: 16,
    paddingVertical: 12,
    marginBottom: 8,
  },

  cover: {
    width: "100%",
    aspectRatio: 2,
    borderRadius: 12,
    backgroundColor: "#cbd5e1",
  },
  coverEdit: {
    position: "absolute",
    right: 10,
    bottom: 10,
    width: 34,
    height: 34,
    borderRadius: 17,
    backgroundColor: "#e4e6eb",
    alignItems: "center",
    justifyContent: "center",
  },

  avatarWrap: { alignSelf: "center", marginTop: -AVATAR / 2 },
  avatarRing: {
    width: AVATAR + 8,
    height: AVATAR + 8,
    borderRadius: (AVATAR + 8) / 2,
    backgroundColor: "#fff",
    borderWidth: 3,
    borderColor: BRAND,
    alignItems: "center",
    justifyContent: "center",
  },
  avatar: {
    width: AVATAR - 4,
    height: AVATAR - 4,
    borderRadius: (AVATAR - 4) / 2,
    backgroundColor: "#e2e8f0",
  },
  avatarEdit: {
    position: "absolute",
    right: 6,
    bottom: 6,
    width: 36,
    height: 36,
    borderRadius: 18,
    backgroundColor: "#e4e6eb",
    borderWidth: 2,
    borderColor: "#fff",
    alignItems: "center",
    justifyContent: "center",
  },

  name: {
    fontSize: 24,
    fontWeight: "800",
    color: "#050505",
    textAlign: "center",
    marginTop: 10,
  },
  username: { fontSize: 14, color: "#65676b", textAlign: "center" },
  bio: {
    fontSize: 15,
    color: "#65676b",
    textAlign: "center",
    marginTop: 6,
    paddingHorizontal: 16,
  },

  actions: { flexDirection: "row", gap: 8, marginTop: 14 },
  primary: {
    flex: 1,
    flexDirection: "row",
    gap: 6,
    height: 38,
    borderRadius: 8,
    backgroundColor: BRAND,
    alignItems: "center",
    justifyContent: "center",
  },
  primaryText: { color: "#fff", fontWeight: "700", fontSize: 15 },
  square: {
    width: 44,
    height: 38,
    borderRadius: 8,
    backgroundColor: "#e4e6eb",
    alignItems: "center",
    justifyContent: "center",
  },
  pressed: { opacity: 0.7 },

  info: {
    marginTop: 14,
    borderTopWidth: StyleSheet.hairlineWidth,
    borderTopColor: "#ced0d4",
    paddingTop: 10,
    gap: 2,
  },
  infoRow: { flexDirection: "row", alignItems: "center", paddingVertical: 7 },
  infoIcon: { width: 28 },
  infoText: { flex: 1, fontSize: 15, color: "#050505" },
  bold: { fontWeight: "700" },
  link: { color: BRAND },

  tabs: { backgroundColor: "#fff", marginBottom: 8, flexGrow: 0 },
  tabsContent: { paddingHorizontal: 8 },
  tab: {
    paddingHorizontal: 14,
    paddingVertical: 12,
    borderBottomWidth: 3,
    borderBottomColor: "transparent",
  },
  tabActive: { borderBottomColor: BRAND },
  tabText: { fontSize: 15, fontWeight: "600", color: "#65676b" },
  tabTextActive: { color: BRAND },

  placeholder: { textAlign: "center", color: "#65676b", paddingVertical: 24 },
  footer: { paddingHorizontal: 16, paddingBottom: 32 },
});
