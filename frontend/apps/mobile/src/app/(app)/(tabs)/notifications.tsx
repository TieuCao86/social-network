import { ActivityIndicator, FlatList, Pressable, RefreshControl, StyleSheet, Text } from "react-native";
import { Tabs } from "expo-router";

import { notification } from "../../../api/client";
import { NotificationRow } from "../../../components/notification/NotificationRow";

const BRAND = "#0d9488";

export default function NotificationsScreen() {
  const q = notification.useNotifications(20);
  const { data: unread = 0 } = notification.useUnreadCount();
  const markAll = notification.useMarkAllRead();

  const items = q.data?.pages.flatMap((p) => p.items) ?? [];

  return (
    <>
      <Tabs.Screen
        options={{
          headerRight: () =>
            unread > 0 ? (
              <Pressable onPress={() => markAll.mutate()} disabled={markAll.isPending} style={s.headerBtn}>
                <Text style={s.headerBtnText}>Đọc tất cả</Text>
              </Pressable>
            ) : null,
        }}
      />

      {q.isLoading ? (
        <ActivityIndicator style={{ marginTop: 32 }} color={BRAND} />
      ) : (
        <FlatList
          style={s.screen}
          data={items}
          keyExtractor={(n) => n.id}
          renderItem={({ item }) => <NotificationRow n={item} />}
          onEndReached={() => {
            if (q.hasNextPage && !q.isFetchingNextPage) q.fetchNextPage();
          }}
          onEndReachedThreshold={0.4}
          refreshControl={
            <RefreshControl
              refreshing={q.isRefetching && !q.isFetchingNextPage}
              onRefresh={() => q.refetch()}
              colors={[BRAND]}
              tintColor={BRAND}
            />
          }
          ListEmptyComponent={<Text style={s.empty}>Bạn chưa có thông báo nào.</Text>}
          ListFooterComponent={q.isFetchingNextPage ? <ActivityIndicator style={{ margin: 16 }} color={BRAND} /> : null}
        />
      )}
    </>
  );
}

const s = StyleSheet.create({
  screen: { flex: 1, backgroundColor: "#fff" },
  empty: { textAlign: "center", color: "#65676b", marginTop: 40 },
  headerBtn: { paddingHorizontal: 16, paddingVertical: 6 },
  headerBtnText: { color: BRAND, fontWeight: "700", fontSize: 15 },
});