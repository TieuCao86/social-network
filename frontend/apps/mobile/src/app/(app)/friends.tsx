import { useState } from "react";
import {
  ActivityIndicator,
  Alert,
  FlatList,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from "react-native";
import { useLocalSearchParams } from "expo-router";
import { getErrorMessage, type RelationList, type UserCard } from "@social/shared";

import { relationship } from "../../api/client";
import { RowButton, UserRow } from "../../components/relationship/UserRow";

const BRAND = "#0d9488";

type ListKind = Exclude<RelationList, "blocked">;
type Tab = ListKind | "suggestions";
type Acts = ReturnType<typeof relationship.useRelationshipActions>;

const TABS: { key: Tab; label: string }[] = [
  { key: "friends", label: "Bạn bè" },
  { key: "received", label: "Lời mời" },
  { key: "sent", label: "Đã gửi" },
  { key: "suggestions", label: "Gợi ý" },
  { key: "followers", label: "Người theo dõi" },
  { key: "following", label: "Đang theo dõi" },
];

const EMPTY: Record<Tab, string> = {
  friends: "Bạn chưa có người bạn nào.",
  received: "Không có lời mời kết bạn nào.",
  sent: "Bạn chưa gửi lời mời nào.",
  suggestions: "Chưa có gợi ý. Hãy kết bạn thêm để nhận gợi ý từ bạn chung.",
  followers: "Chưa có ai theo dõi bạn.",
  following: "Bạn chưa theo dõi ai.",
};

const err = { onError: (e: unknown) => Alert.alert("Lỗi", getErrorMessage(e)) };

export default function FriendsScreen() {
  const params = useLocalSearchParams<{ tab?: string }>();
  const [tab, setTab] = useState<Tab>(TABS.find((t) => t.key === params.tab)?.key ?? "friends");
  const actions = relationship.useRelationshipActions();

  return (
    <View style={s.screen}>
      <ScrollView horizontal showsHorizontalScrollIndicator={false} style={s.chipBar} contentContainerStyle={s.chips}>
        {TABS.map((t) => {
          const on = tab === t.key;
          return (
            <Pressable key={t.key} onPress={() => setTab(t.key)} style={[s.chip, on && s.chipOn]}>
              <Text style={[s.chipText, on && s.chipTextOn]}>{t.label}</Text>
            </Pressable>
          );
        })}
      </ScrollView>

      {tab === "suggestions" ? (
        <SuggestionList actions={actions} />
      ) : (
        <RelationFlatList key={tab} kind={tab} actions={actions} />
      )}
    </View>
  );
}

function RelationFlatList({ kind, actions }: { kind: ListKind; actions: Acts }) {
  const q = relationship.useRelationList(kind);
  const users = q.data?.pages.flatMap((p) => p.content) ?? [];

  if (q.isLoading) return <ActivityIndicator style={{ marginTop: 32 }} color={BRAND} />;

  return (
    <FlatList
      data={users}
      keyExtractor={(u) => u.userId}
      renderItem={({ item }) => (
        <UserRow user={item}>
          <RowActions kind={kind} user={item} a={actions} />
        </UserRow>
      )}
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
      ListEmptyComponent={<Text style={s.empty}>{EMPTY[kind]}</Text>}
      ListFooterComponent={q.isFetchingNextPage ? <ActivityIndicator style={{ margin: 16 }} color={BRAND} /> : null}
      ItemSeparatorComponent={() => <View style={s.sep} />}
    />
  );
}

function RowActions({ kind, user, a }: { kind: ListKind; user: UserCard; a: Acts }) {
  const id = user.userId;
  const name = user.fullName || user.username;
  const busy = (m: { isPending: boolean; variables?: unknown }) => m.isPending && m.variables === id;

  switch (kind) {
    case "friends":
      return (
        <RowButton
          label="Hủy kết bạn"
          disabled={busy(a.unfriend)}
          onPress={() =>
            Alert.alert("Hủy kết bạn", `Hủy kết bạn với ${name}?`, [
              { text: "Không", style: "cancel" },
              { text: "Hủy kết bạn", style: "destructive", onPress: () => a.unfriend.mutate(id, err) },
            ])
          }
        />
      );
    case "received":
      return (
        <>
          <RowButton primary label="Xác nhận" disabled={busy(a.accept) || busy(a.reject)} onPress={() => a.accept.mutate(id, err)} />
          <RowButton label="Xóa" disabled={busy(a.accept) || busy(a.reject)} onPress={() => a.reject.mutate(id, err)} />
        </>
      );
    case "sent":
      return <RowButton label="Hủy lời mời" disabled={busy(a.cancel)} onPress={() => a.cancel.mutate(id, err)} />;
    case "following":
      return <RowButton label="Bỏ theo dõi" disabled={busy(a.unfollow)} onPress={() => a.unfollow.mutate(id, err)} />;
    default:
      return null; // followers: bấm vào hàng để xem trang
  }
}

function SuggestionList({ actions: a }: { actions: Acts }) {
  const q = relationship.useSuggestions(30);
  const [sent, setSent] = useState<string[]>([]);
  const [hidden, setHidden] = useState<string[]>([]);
  const users = (q.data ?? []).filter((u) => !hidden.includes(u.userId));

  if (q.isLoading) return <ActivityIndicator style={{ marginTop: 32 }} color={BRAND} />;

  return (
    <FlatList
      data={users}
      keyExtractor={(u) => u.userId}
      renderItem={({ item }) => {
        const id = item.userId;
        return (
          <UserRow user={item}>
            {sent.includes(id) ? (
              <>
                <RowButton label="Đã gửi" disabled />
                <RowButton
                  label="Hủy"
                  onPress={() =>
                    a.cancel.mutate(id, { ...err, onSuccess: () => setSent((prev) => prev.filter((x) => x !== id)) })
                  }
                />
              </>
            ) : (
              <>
                <RowButton
                  primary
                  label="Thêm bạn bè"
                  disabled={a.send.isPending && a.send.variables === id}
                  onPress={() => a.send.mutate(id, { ...err, onSuccess: () => setSent((prev) => [...prev, id]) })}
                />
                <RowButton label="Gỡ" onPress={() => setHidden((prev) => [...prev, id])} />
              </>
            )}
          </UserRow>
        );
      }}
      refreshControl={
        <RefreshControl refreshing={q.isRefetching} onRefresh={() => q.refetch()} colors={[BRAND]} tintColor={BRAND} />
      }
      ListEmptyComponent={<Text style={s.empty}>{EMPTY.suggestions}</Text>}
      ItemSeparatorComponent={() => <View style={s.sep} />}
    />
  );
}

const s = StyleSheet.create({
  screen: { flex: 1, backgroundColor: "#fff" },
  chipBar: { flexGrow: 0, borderBottomWidth: StyleSheet.hairlineWidth, borderBottomColor: "#dadde1" },
  chips: { paddingHorizontal: 12, paddingVertical: 10, gap: 8 },
  chip: { paddingHorizontal: 14, height: 34, borderRadius: 17, backgroundColor: "#e4e6eb", justifyContent: "center" },
  chipOn: { backgroundColor: "#ccfbf1" },
  chipText: { fontSize: 14, fontWeight: "600", color: "#050505" },
  chipTextOn: { color: BRAND },
  empty: { textAlign: "center", color: "#65676b", marginTop: 40, paddingHorizontal: 24 },
  sep: { height: StyleSheet.hairlineWidth, backgroundColor: "#e4e6eb", marginLeft: 88 },
});