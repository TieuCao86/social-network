import type { ReactNode } from "react";
import { Pressable, StyleSheet, Text, View } from "react-native";
import { router } from "expo-router";
import type { UserCard } from "@social/shared";

import { Avatar } from "../ui/Avatar";

const BRAND = "#0d9488";

type Props = {
  user: UserCard;
  children?: ReactNode;
  /** undefined = tự hiện "N bạn chung"; null = không hiện dòng phụ */
  sub?: string | null;
  /** false: không mở trang cá nhân (vd. người đã chặn) */
  pressable?: boolean;
};

export function UserRow({ user, children, sub, pressable = true }: Props) {
  const name = user.fullName || user.username;
  const subtitle =
    sub !== undefined ? sub : user.mutualFriendCount > 0 ? `${user.mutualFriendCount} bạn chung` : null;
  const open = pressable
    ? () => router.push({ pathname: "/user/[id]", params: { id: user.userId } })
    : undefined;

  return (
    <View style={s.row}>
      <Pressable onPress={open}>
        <Avatar path={user.avatarUrl} name={name} size={60} />
      </Pressable>

      <View style={s.body}>
        <Pressable onPress={open}>
          <Text style={s.name} numberOfLines={1}>
            {name}
          </Text>
          {subtitle ? <Text style={s.sub}>{subtitle}</Text> : null}
        </Pressable>
        {children ? <View style={s.actions}>{children}</View> : null}
      </View>
    </View>
  );
}

export function RowButton({
  label,
  onPress,
  primary,
  disabled,
}: {
  label: string;
  onPress?: () => void;
  primary?: boolean;
  disabled?: boolean;
}) {
  return (
    <Pressable
      disabled={disabled}
      onPress={onPress}
      style={({ pressed }) => [s.btn, primary ? s.btnPrimary : s.btnGray, (pressed || disabled) && s.dim]}
    >
      <Text style={primary ? s.btnPrimaryText : s.btnGrayText}>{label}</Text>
    </Pressable>
  );
}

const s = StyleSheet.create({
  row: { flexDirection: "row", gap: 12, paddingHorizontal: 16, paddingVertical: 10, backgroundColor: "#fff" },
  body: { flex: 1, justifyContent: "center", gap: 6 },
  name: { fontSize: 16, fontWeight: "700", color: "#050505" },
  sub: { fontSize: 13, color: "#65676b", marginTop: 1 },
  actions: { flexDirection: "row", gap: 8 },
  btn: { flex: 1, height: 34, borderRadius: 8, alignItems: "center", justifyContent: "center" },
  btnPrimary: { backgroundColor: BRAND },
  btnGray: { backgroundColor: "#e4e6eb" },
  btnPrimaryText: { color: "#fff", fontWeight: "700", fontSize: 14 },
  btnGrayText: { color: "#050505", fontWeight: "700", fontSize: 14 },
  dim: { opacity: 0.6 },
});