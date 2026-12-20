import { ActivityIndicator, Alert, FlatList, RefreshControl, StyleSheet, Text, View } from "react-native";
import { getErrorMessage } from "@social/shared";

import { relationship } from "../../api/client";
import { RowButton, UserRow } from "../../components/relationship/UserRow";

const BRAND = "#0d9488";

export default function BlockedScreen() {
  const q = relationship.useRelationList("blocked");
  const unblock = relationship.useUnblock();
  const users = q.data?.pages.flatMap((p) => p.content) ?? [];

  if (q.isLoading) return <ActivityIndicator style={{ marginTop: 32 }} color={BRAND} />;

  return (
    <FlatList
      style={s.screen}
      data={users}
      keyExtractor={(u) => u.userId}
      ListHeaderComponent={
        <Text style={s.note}>
          Người bị chặn không xem được bài viết của bạn, không gửi lời mời kết bạn hay theo dõi bạn được. Bỏ chặn
          không tự kết bạn lại.
        </Text>
      }
      renderItem={({ item }) => {
        const name = item.fullName || item.username;
        return (
          <UserRow
            user={item}
            pressable={false}
            sub={item.since ? `Đã chặn ${new Date(item.since).toLocaleDateString("vi-VN")}` : null}
          >
            <RowButton
              label="Bỏ chặn"
              disabled={unblock.isPending && unblock.variables === item.userId}
              onPress={() =>
                Alert.alert("Bỏ chặn", `Bỏ chặn ${name}?`, [
                  { text: "Không", style: "cancel" },
                  {
                    text: "Bỏ chặn",
                    onPress: () =>
                      unblock.mutate(item.userId, { onError: (e: unknown) => Alert.alert("Lỗi", getErrorMessage(e)) }),
                  },
                ])
              }
            />
          </UserRow>
        );
      }}
      onEndReached={() => {
        if (q.hasNextPage && !q.isFetchingNextPage) q.fetchNextPage();
      }}
      refreshControl={
        <RefreshControl refreshing={q.isRefetching} onRefresh={() => q.refetch()} colors={[BRAND]} tintColor={BRAND} />
      }
      ListEmptyComponent={<Text style={s.empty}>Bạn chưa chặn ai.</Text>}
      ItemSeparatorComponent={() => <View style={s.sep} />}
    />
  );
}

const s = StyleSheet.create({
  screen: { flex: 1, backgroundColor: "#fff" },
  note: { fontSize: 13, color: "#65676b", padding: 16, paddingBottom: 8 },
  empty: { textAlign: "center", color: "#65676b", marginTop: 32 },
  sep: { height: StyleSheet.hairlineWidth, backgroundColor: "#e4e6eb", marginLeft: 88 },
});