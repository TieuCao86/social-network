import type { ComponentProps } from "react";
import { Alert, Pressable, StyleSheet, Text, View } from "react-native";
import { Feather } from "@expo/vector-icons";
import { useQueryClient } from "@tanstack/react-query";
import { getErrorMessage, queryKeys, type RelationshipStatus } from "@social/shared";

import { relationship } from "../../api/client";

const BRAND = "#0d9488";
type IconName = ComponentProps<typeof Feather>["name"];

type Props = { userId: string; status?: RelationshipStatus | null };

export function RelationshipActions({ userId, status }: Props) {
  const qc = useQueryClient();

  const send = relationship.useSendFriendRequest();
  const accept = relationship.useAcceptFriendRequest();
  const reject = relationship.useRejectFriendRequest();
  const cancel = relationship.useCancelFriendRequest();
  const unfriend = relationship.useUnfriend();
  const follow = relationship.useFollow();
  const unfollow = relationship.useUnfollow();

  const busy = [send, accept, reject, cancel, unfriend, follow, unfollow].some((m) => m.isPending);

  const opts = {
    onSettled: () => qc.invalidateQueries({ queryKey: queryKeys.profiles.all }),
    onError: (err: unknown) => Alert.alert("Lỗi", getErrorMessage(err)),
  };

  const st = status ?? "NONE";
  const isFollowing = st === "FOLLOWING" || st === "FOLLOWING_EACH_OTHER";

  // ----- Nút chính -----
  let primary: { label: string; icon: IconName; filled: boolean; onPress: () => void };

  switch (st) {
    case "FRIENDS":
      primary = {
        label: "Bạn bè", icon: "user-check", filled: false,
        onPress: () => Alert.alert("Bạn bè", undefined, [
          { text: "Hủy kết bạn", style: "destructive", onPress: () => unfriend.mutate(userId, opts) },
          { text: "Đóng", style: "cancel" },
        ]),
      };
      break;

    case "REQUEST_SENT":
      primary = { label: "Hủy lời mời", icon: "user-x", filled: false, onPress: () => cancel.mutate(userId, opts) };
      break;

    case "REQUEST_RECEIVED":
      primary = {
        label: "Phản hồi", icon: "user-plus", filled: true,
        onPress: () => Alert.alert("Lời mời kết bạn", undefined, [
          { text: "Xác nhận", onPress: () => accept.mutate(userId, opts) },
          { text: "Xóa lời mời", style: "destructive", onPress: () => reject.mutate(userId, opts) },
          { text: "Đóng", style: "cancel" },
        ]),
      };
      break;

    default: // NONE, FOLLOWING, FOLLOWED_BY, FOLLOWING_EACH_OTHER
      primary = { label: "Thêm bạn bè", icon: "user-plus", filled: true, onPress: () => send.mutate(userId, opts) };
  }

  // ----- Menu "…" -----
  const openMore = () => {
    const followOption =
      st === "FRIENDS" || st === "REQUEST_SENT" || st === "REQUEST_RECEIVED"
        ? []
        : isFollowing
          ? [{ text: "Bỏ theo dõi", style: "destructive" as const, onPress: () => unfollow.mutate(userId, opts) }]
          : [{ text: st === "FOLLOWED_BY" ? "Theo dõi lại" : "Theo dõi", onPress: () => follow.mutate(userId, opts) }];

    Alert.alert("Tùy chọn", undefined, [...followOption, { text: "Đóng", style: "cancel" }]);
  };

  return (
    <View style={s.row}>
      <Pressable
        disabled={busy}
        onPress={primary.onPress}
        style={({ pressed }) => [s.primary, primary.filled ? s.filled : s.outline, (pressed || busy) && s.dim]}
      >
        <Feather name={primary.icon} size={16} color={primary.filled ? "#fff" : "#050505"} />
        <Text style={primary.filled ? s.filledText : s.outlineText}>{primary.label}</Text>
      </Pressable>

      <Pressable style={({ pressed }) => [s.square, pressed && s.dim]} onPress={() => Alert.alert("Nhắn tin", "Tính năng sắp có.")}>
        <Feather name="message-circle" size={18} color="#050505" />
      </Pressable>

      <Pressable style={({ pressed }) => [s.square, pressed && s.dim]} onPress={openMore} disabled={busy}>
        <Feather name="more-horizontal" size={18} color="#050505" />
      </Pressable>
    </View>
  );
}

const s = StyleSheet.create({
  row: { flex: 1, flexDirection: "row", gap: 8 },
  primary: { flex: 1, flexDirection: "row", gap: 6, height: 38, borderRadius: 8, alignItems: "center", justifyContent: "center" },
  filled: { backgroundColor: BRAND },
  outline: { backgroundColor: "#e4e6eb" },
  filledText: { color: "#fff", fontWeight: "700", fontSize: 15 },
  outlineText: { color: "#050505", fontWeight: "700", fontSize: 15 },
  square: { width: 44, height: 38, borderRadius: 8, backgroundColor: "#e4e6eb", alignItems: "center", justifyContent: "center" },
  dim: { opacity: 0.6 },
});