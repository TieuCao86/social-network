import type { ComponentProps } from "react";
import { Pressable, StyleSheet, Text, View } from "react-native";
import { Feather } from "@expo/vector-icons";
import { router } from "expo-router";
import {
  formatRelativeTime,
  notificationParts,
  notificationTarget,
  type NotificationResponse,
  type NotificationType,
} from "@social/shared";

import { notification } from "../../api/client";
import { Avatar } from "../ui/Avatar";

const BRAND = "#0d9488";
type IconName = ComponentProps<typeof Feather>["name"];

const BADGE: Record<NotificationType, { icon: IconName; bg: string }> = {
  FRIEND_REQUEST: { icon: "user-plus", bg: BRAND },
  FRIEND_ACCEPTED: { icon: "user-check", bg: BRAND },
  NEW_FOLLOWER: { icon: "rss", bg: "#0ea5e9" },
  POST_REACTION: { icon: "heart", bg: "#f43f5e" },
  POST_COMMENT: { icon: "message-circle", bg: "#10b981" },
  COMMENT_REPLY: { icon: "message-circle", bg: "#10b981" },
  FRIEND_POST: { icon: "file-text", bg: "#6366f1" },
  NEW_MESSAGE: { icon: "mail", bg: "#8b5cf6" },
};

export function NotificationRow({ n }: { n: NotificationResponse }) {
  const markRead = notification.useMarkRead();
  const { actor, rest } = notificationParts(n);
  const badge = BADGE[n.type];

  const open = () => {
    if (!n.read) markRead.mutate(n.id);
    const t = notificationTarget(n);
    if (t.kind === "profile") router.push({ pathname: "/user/[id]", params: { id: t.id } });
    else router.push({ pathname: "/post/[id]", params: { id: t.id } });
  };

  return (
    <Pressable onPress={open} style={({ pressed }) => [s.row, !n.read && s.unread, pressed && s.pressed]}>
      <View>
        <Avatar path={n.actor.avatarUrl} name={n.actor.fullName || n.actor.username} size={56} />
        <View style={[s.badge, { backgroundColor: badge.bg }]}>
          <Feather name={badge.icon} size={12} color="#fff" />
        </View>
      </View>

      <View style={s.body}>
        <Text style={s.text} numberOfLines={3}>
          <Text style={s.bold}>{actor}</Text> {rest}
        </Text>
        <Text style={[s.time, !n.read && s.timeUnread]}>{formatRelativeTime(n.createdAt)}</Text>
      </View>

      {!n.read && <View style={s.dot} />}
    </Pressable>
  );
}

const s = StyleSheet.create({
  row: { flexDirection: "row", alignItems: "center", gap: 12, paddingHorizontal: 16, paddingVertical: 10, backgroundColor: "#fff" },
  unread: { backgroundColor: "#f0fdfa" },
  pressed: { opacity: 0.7 },
  badge: {
    position: "absolute",
    right: -2,
    bottom: -2,
    width: 24,
    height: 24,
    borderRadius: 12,
    alignItems: "center",
    justifyContent: "center",
    borderWidth: 2,
    borderColor: "#fff",
  },
  body: { flex: 1 },
  text: { fontSize: 15, color: "#050505", lineHeight: 20 },
  bold: { fontWeight: "700" },
  time: { fontSize: 13, color: "#65676b", marginTop: 2 },
  timeUnread: { color: BRAND, fontWeight: "600" },
  dot: { width: 12, height: 12, borderRadius: 6, backgroundColor: BRAND },
});