import { useEffect, useState } from "react";
import { ActivityIndicator, FlatList, Pressable, StyleSheet, Text, TextInput, View } from "react-native";
import { router } from "expo-router";
import { getRelationshipText, toAbsoluteUrl } from "@social/shared";
import { profile } from "../../api/client";
import { AuthImage } from "../../components/ui/AuthImage";

function useDebounce<T>(value: T, ms = 400) {
  const [v, setV] = useState(value);
  useEffect(() => {
    const t = setTimeout(() => setV(value), ms);
    return () => clearTimeout(t);
  }, [value, ms]);
  return v;
}

export default function SearchScreen() {
  const [text, setText] = useState("");
  const keyword = useDebounce(text.trim());
  const q = profile.useSearchUsers(keyword);

  const users = q.data?.pages.flatMap((p) => p.content) ?? [];

  return (
    <View style={s.container}>
      <TextInput style={s.input} placeholder="Tìm theo tên hoặc username…" value={text}
        onChangeText={setText} autoCapitalize="none" autoCorrect={false} returnKeyType="search" clearButtonMode="while-editing" />

      <FlatList
        data={users}
        keyExtractor={(u) => u.userId}
        keyboardShouldPersistTaps="handled"
        onEndReachedThreshold={0.4}
        onEndReached={() => q.hasNextPage && !q.isFetchingNextPage && q.fetchNextPage()}
        ListEmptyComponent={
          q.isFetching ? <ActivityIndicator style={{ marginTop: 24 }} color="#0d9488" />
          : keyword ? <Text style={s.empty}>Không tìm thấy “{keyword}”</Text>
          : <Text style={s.empty}>Nhập từ khóa để tìm bạn bè</Text>
        }
        ListFooterComponent={q.isFetchingNextPage ? <ActivityIndicator color="#0d9488" /> : null}
        renderItem={({ item }) => (
          <Pressable style={s.row} onPress={() => router.push(`/user/${item.userId}`)}>
            <AuthImage path={item.avatarFileId ? `/api/files/${item.avatarFileId}` : null} style={s.avatar} />
            <View style={{ flex: 1 }}>
              <Text style={s.name}>{item.fullName || item.username}</Text>
              <Text style={s.sub}>@{item.username}</Text>
            </View>
            {item.relationshipStatus !== "NONE" && (
              <Text style={s.badge}>{getRelationshipText(item.relationshipStatus)}</Text>
            )}
          </Pressable>
        )}
      />
    </View>
  );
}

const s = StyleSheet.create({
  container: { flex: 1, padding: 16, backgroundColor: "#F8FAFC" },
  input: { borderWidth: 1, borderColor: "#cbd5e1", borderRadius: 12, padding: 12, backgroundColor: "#fff", marginBottom: 12 },
  row: { flexDirection: "row", alignItems: "center", gap: 12, paddingVertical: 10 },
  avatar: { width: 48, height: 48, borderRadius: 24, backgroundColor: "#e2e8f0" },
  name: { fontWeight: "700", color: "#0f172a" },
  sub: { color: "#64748b", fontSize: 13 },
  badge: { fontSize: 12, color: "#0d9488" },
  empty: { textAlign: "center", color: "#64748b", marginTop: 24 },
});