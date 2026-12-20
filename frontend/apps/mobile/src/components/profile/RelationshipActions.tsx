import type { ComponentProps } from "react";
import { Alert, Pressable, StyleSheet, Text, View } from "react-native";
import { Feather } from "@expo/vector-icons";
import { getErrorMessage } from "@social/shared";

import { relationship } from "../../api/client";

const BRAND = "#0d9488";
type IconName = ComponentProps<typeof Feather>["name"];

type Props = { userId: string; name?: string };

export function RelationshipActions({ userId, name = "người này" }: Props) {
  const { data: r } = relationship.useRelationship(userId);
  const a = relationship.useRelationshipActions();
  const busy = Object.values(a).some((m) => m.isPending);

  const opts = { onError: (err: unknown) => Alert.alert("Lỗi", getErrorMessage(err)) };

  if (!r) {
    return (
      <View style={s.row}>
        <View style={[s.primary, s.outline, s.dim]} />
      </View>
    );
  }

  if (r.blocking) {
    return (
      <View style={s.row}>
        <Pressable
          disabled={busy}
          onPress={() =>
            Alert.alert("Bỏ chặn", `Bỏ chặn ${name}?`, [
              { text: "Không", style: "cancel" },
              { text: "Bỏ chặn", onPress: () => a.unblock.mutate(userId, opts) },
            ])
          }
          style={({ pressed }) => [s.primary, s.outline, (pressed || busy) && s.dim]}
        >
          <Feather name="slash" size={16} color="#050505" />
          <Text style={s.outlineText}>Bỏ chặn</Text>
        </Pressable>
      </View>
    );
  }

  if (r.blockedBy) {
    return <Text style={s.note}>Bạn không thể tương tác với người này.</Text>;
  }

  // ----- Nút chính -----
  let primary: { label: string; icon: IconName; filled: boolean; onPress: () => void };

  if (r.friend) {
    primary = {
      label: "Bạn bè",
      icon: "user-check",
      filled: false,
      onPress: () =>
        Alert.alert("Bạn bè", undefined, [
          { text: "Hủy kết bạn", style: "destructive", onPress: () => a.unfriend.mutate(userId, opts) },
          { text: "Đóng", style: "cancel" },
        ]),
    };
  } else if (r.requestReceived) {
    primary = {
      label: "Phản hồi",
      icon: "user-plus",
      filled: true,
      onPress: () =>
        Alert.alert("Lời mời kết bạn", undefined, [
          { text: "Xác nhận", onPress: () => a.accept.mutate(userId, opts) },
          { text: "Xóa lời mời", style: "destructive", onPress: () => a.reject.mutate(userId, opts) },
          { text: "Đóng", style: "cancel" },
        ]),
    };
  } else if (r.requestSent) {
    primary = { label: "Hủy lời mời", icon: "user-x", filled: false, onPress: () => a.cancel.mutate(userId, opts) };
  } else {
    primary = { label: "Thêm bạn bè", icon: "user-plus", filled: true, onPress: () => a.send.mutate(userId, opts) };
  }

  // ----- Menu "…": theo dõi + chặn -----
  const openMore = () => {
    const followOption = r.following
      ? { text: "Bỏ theo dõi", onPress: () => a.unfollow.mutate(userId, opts) }
      : { text: r.followedBy ? "Theo dõi lại" : "Theo dõi", onPress: () => a.follow.mutate(userId, opts) };

    const confirmBlock = () =>
      Alert.alert(`Chặn ${name}?`, "Hai bạn sẽ hủy kết bạn, bỏ theo dõi nhau và không thấy bài viết của nhau.", [
        { text: "Không", style: "cancel" },
        { text: "Chặn", style: "destructive", onPress: () => a.block.mutate(userId, opts) },
      ]);

    Alert.alert("Tùy chọn", r.mutualFriendCount > 0 ? `${r.mutualFriendCount} bạn chung` : undefined, [
      followOption,
      { text: "Chặn", style: "destructive", onPress: confirmBlock },
      { text: "Đóng", style: "cancel" },
    ]);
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

      <Pressable
        style={({ pressed }) => [s.square, pressed && s.dim]}
        onPress={() => Alert.alert("Nhắn tin", "Tính năng sắp có.")}
      >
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
  note: { flex: 1, color: "#65676b", fontSize: 14, paddingVertical: 8 },
});