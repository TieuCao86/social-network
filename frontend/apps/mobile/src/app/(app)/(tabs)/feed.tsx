import type { ComponentProps } from "react";
import {
  ActivityIndicator, Alert, FlatList, Pressable, RefreshControl,
  ScrollView, StyleSheet, Text, View,
} from "react-native";
import { Feather } from "@expo/vector-icons";
import { router } from "expo-router";
import { useSafeAreaInsets } from "react-native-safe-area-context";

import { post, profile } from "../../../api/client";
import { PostCard } from "../../../components/post/PostCard";
import { AuthImage } from "../../../components/ui/AuthImage";
import { Avatar } from "../../../components/ui/Avatar";
import { BrandLogo } from "../../../components/ui/BrandLogo";

const BRAND = "#0d9488";
type IconName = ComponentProps<typeof Feather>["name"];

function CircleButton({ icon, onPress }: { icon: IconName; onPress: () => void }) {
  return (
    <Pressable style={({ pressed }) => [s.circle, pressed && { opacity: 0.7 }]} onPress={onPress} hitSlop={4}>
      <Feather name={icon} size={20} color="#050505" />
    </Pressable>
  );
}

function FeedHeader({ avatarUrl, name }: { avatarUrl?: string; name?: string }) {
  return (
    <View style={s.header}>
      <BrandLogo />
      <View style={s.headerRight}>
        <CircleButton icon="search" onPress={() => router.push("/search")} />
        <CircleButton icon="message-circle" onPress={() => Alert.alert("Tin nhắn", "Tính năng sắp có.")} />
        <Pressable onPress={() => router.push("/profile")} hitSlop={4}>
          <Avatar path={avatarUrl} name={name} size={40} />
        </Pressable>
      </View>
    </View>
  );
}

function ComposerAction({ icon, color, label, onPress }: { icon: IconName; color: string; label: string; onPress: () => void }) {
  return (
    <Pressable style={({ pressed }) => [s.composerAction, pressed && { backgroundColor: "#f0f2f5" }]} onPress={onPress}>
      <Feather name={icon} size={18} color={color} />
      <Text style={s.composerActionText}>{label}</Text>
    </Pressable>
  );
}

function Composer({ avatarUrl, name }: { avatarUrl?: string; name?: string }) {
  return (
    <View style={s.block}>
      <View style={s.composerRow}>
        <Pressable onPress={() => router.push("/profile")}>
          <Avatar path={avatarUrl} name={name} size={42} />
        </Pressable>
        <Pressable style={s.composerInput} onPress={() => router.push("/create-post")}>
          <Text style={s.composerPlaceholder}>Bạn đang nghĩ gì?</Text>
        </Pressable>
      </View>
      <View style={s.composerActions}>
        <ComposerAction icon="video" color="#e42645" label="Trực tiếp" onPress={() => Alert.alert("Trực tiếp", "Tính năng sắp có.")} />
        <View style={s.vDivider} />
        <ComposerAction
          icon="image"
          color="#45bd62"
          label="Ảnh"
          onPress={() => router.push({ pathname: "/create-post", params: { photo: "1" } })}
        />
        <View style={s.vDivider} />
        <ComposerAction icon="map-pin" color="#f5533d" label="Check in" onPress={() => Alert.alert("Check in", "Tính năng sắp có.")} />
      </View>
    </View>
  );
}

function Stories({ avatarUrl, name }: { avatarUrl?: string; name?: string }) {
  return (
    <ScrollView horizontal showsHorizontalScrollIndicator={false} style={s.block} contentContainerStyle={s.stories}>
      <Pressable style={s.story} onPress={() => Alert.alert("Tin", "Tính năng sắp có.")}>
        {avatarUrl ? (
          <AuthImage path={avatarUrl} style={s.storyImage} />
        ) : (
          <View style={[s.storyImage, s.storyEmpty]}>
            <Avatar name={name} size={64} />
          </View>
        )}
        <View style={s.storyPlus}>
          <Feather name="plus" size={22} color={BRAND} />
        </View>
        <Text style={s.storyLabel}>Tạo tin</Text>
      </Pressable>
    </ScrollView>
  );
}

export default function FeedScreen() {
  const insets = useSafeAreaInsets();
  const me = profile.useMyProfile();
  const feed = post.useFeed();

  const posts = feed.data?.pages.flatMap((p) => p.items) ?? [];
  const myName = me.data?.fullName || me.data?.username;

  const onRefresh = () => {
    feed.refetch();
    me.refetch();
  };

  return (
    <View style={[s.screen, { paddingTop: insets.top }]}>
      <FlatList
        data={posts}
        keyExtractor={(p) => p.postId}
        renderItem={({ item }) => <PostCard post={item} currentUserId={me.data?.userId} />}
        ItemSeparatorComponent={() => <View style={s.sep} />}
        ListHeaderComponent={
          <>
            <FeedHeader avatarUrl={me.data?.avatarUrl} name={myName} />
            <Composer avatarUrl={me.data?.avatarUrl} name={myName} />
            <View style={s.sep} />
            <Stories avatarUrl={me.data?.avatarUrl} name={myName} />
            <View style={s.sep} />
            {feed.isLoading && <ActivityIndicator style={{ marginVertical: 24 }} color={BRAND} />}
            {feed.isError && <Text style={s.notice}>Không thể tải bảng tin. Kéo xuống để thử lại.</Text>}
            {!feed.isLoading && !feed.isError && posts.length === 0 && (
              <Text style={s.notice}>Chưa có bài viết nào. Hãy kết bạn hoặc đăng bài đầu tiên!</Text>
            )}
          </>
        }
        ListFooterComponent={
          feed.isFetchingNextPage ? (
            <ActivityIndicator style={{ marginVertical: 16 }} color={BRAND} />
          ) : !feed.hasNextPage && posts.length > 0 ? (
            <Text style={s.end}>Bạn đã xem hết bài viết.</Text>
          ) : null
        }
        onEndReachedThreshold={0.5}
        onEndReached={() => {
          if (feed.hasNextPage && !feed.isFetchingNextPage) feed.fetchNextPage();
        }}
        refreshControl={
          <RefreshControl
            refreshing={feed.isRefetching && !feed.isFetchingNextPage}
            onRefresh={onRefresh}
            tintColor={BRAND}
          />
        }
      />
    </View>
  );
}

const s = StyleSheet.create({
  screen: { flex: 1, backgroundColor: "#fff" },
  sep: { height: 8, backgroundColor: "#c9ccd1" },
  block: { backgroundColor: "#fff" },

  header: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    paddingHorizontal: 14,
    paddingTop: 6,
    paddingBottom: 8,
  },
  brand: { flexShrink: 1, fontSize: 28, fontWeight: "800", color: BRAND, letterSpacing: -1 },
  brandAccent: { color: "#0f766e" },
  headerRight: { flexDirection: "row", gap: 8 },
  circle: { width: 40, height: 40, borderRadius: 20, backgroundColor: "#e4e6eb", alignItems: "center", justifyContent: "center" },

  composerRow: { flexDirection: "row", alignItems: "center", gap: 10, paddingHorizontal: 12, paddingVertical: 10 },
  composerInput: { flex: 1, height: 40, borderRadius: 20, borderWidth: 1, borderColor: "#ced0d4", justifyContent: "center", paddingHorizontal: 16 },
  composerPlaceholder: { fontSize: 16, color: "#65676b" },
  composerActions: { flexDirection: "row", alignItems: "center", borderTopWidth: StyleSheet.hairlineWidth, borderTopColor: "#ced0d4" },
  composerAction: { flex: 1, flexDirection: "row", gap: 6, alignItems: "center", justifyContent: "center", paddingVertical: 10 },
  composerActionText: { fontSize: 14, fontWeight: "600", color: "#65676b" },
  vDivider: { width: StyleSheet.hairlineWidth, height: 22, backgroundColor: "#ced0d4" },

  stories: { padding: 12, gap: 8 },
  story: { width: 110, height: 190, borderRadius: 12, overflow: "hidden", backgroundColor: "#e4e6eb" },
  storyImage: { width: "100%", height: "100%", backgroundColor: "#cbd5e1" },
  storyEmpty: { backgroundColor: "#ccfbf1", alignItems: "center", justifyContent: "center" },
  storyPlus: { position: "absolute", top: 10, left: 10, width: 36, height: 36, borderRadius: 18, backgroundColor: "#fff", alignItems: "center", justifyContent: "center" },
  storyLabel: { position: "absolute", left: 10, bottom: 10, right: 10, color: "#fff", fontWeight: "700", fontSize: 13, textShadowColor: "rgba(0,0,0,0.6)", textShadowRadius: 4 },

  notice: { textAlign: "center", color: "#65676b", padding: 24 },
  end: { textAlign: "center", color: "#8a8d91", paddingVertical: 20 },
});