import { useEffect, useState, type ComponentProps } from "react";
import { Alert, Pressable, Share, StyleSheet, Text, View } from "react-native";
import { Feather } from "@expo/vector-icons";
import { router } from "expo-router";
import {
  formatRelativeTime,
  getErrorMessage,
  ReactionType,
  type PostResponse,
  type PostVisibility,
} from "@social/shared";

import { post as postHooks } from "../../api/client";
import { AuthImage } from "../ui/AuthImage";

const BRAND = "#0d9488";
type IconName = ComponentProps<typeof Feather>["name"];

const REACTIONS = [
  { type: ReactionType.LIKE, emoji: "👍", label: "Thích", color: BRAND },
  { type: ReactionType.LOVE, emoji: "❤️", label: "Yêu thích", color: "#f33e58" },
  { type: ReactionType.HAHA, emoji: "😂", label: "Haha", color: "#f7b125" },
  { type: ReactionType.WOW, emoji: "😮", label: "Wow", color: "#f7b125" },
  { type: ReactionType.SAD, emoji: "😢", label: "Buồn", color: "#f7b125" },
  { type: ReactionType.ANGRY, emoji: "😡", label: "Phẫn nộ", color: "#e9710f" },
];

const VISIBILITY_ICON: Record<PostVisibility, IconName> = {
  PUBLIC: "globe",
  FRIENDS: "users",
  PRIVATE: "lock",
};

const fileUrl = (fileId?: string | null) => (fileId ? `/api/files/${fileId}` : null);

export function PostCard({ post, currentUserId }: { post: PostResponse; currentUserId?: string }) {
  const [myReaction, setMyReaction] = useState<ReactionType | null>(post.currentUserReaction ?? null);
  const [count, setCount] = useState(post.totalReactions ?? 0);
  const [picker, setPicker] = useState(false);
  const [expanded, setExpanded] = useState(false);

  useEffect(() => {
    setMyReaction(post.currentUserReaction ?? null);
    setCount(post.totalReactions ?? 0);
  }, [post.postId, post.currentUserReaction, post.totalReactions]);

  const react = postHooks.useReactToPost();
  const remove = postHooks.useDeletePost();

  const author = post.author;
  const authorName = author.fullName || author.username;
  const isMine = !!currentUserId && currentUserId === author.userId;

  const media = [...(post.mediaList ?? [])].sort((a, b) => a.sortOrder - b.sortOrder);
  const first = media[0];

  const active = REACTIONS.find((r) => r.type === myReaction);
  const top = (post.topReactions ?? [])
    .slice(0, 3)
    .map((t) => REACTIONS.find((r) => r.type === t))
    .filter((r): r is (typeof REACTIONS)[number] => !!r);
  const shownTop = top.length ? top : active ? [active] : [];

  const handleReact = (type: ReactionType) => {
    setPicker(false);
    const prevReaction = myReaction;
    const prevCount = count;
    const removing = prevReaction === type;

    // Cập nhật lạc quan, lỗi thì trả lại
    setMyReaction(removing ? null : type);
    setCount((c) => (removing ? Math.max(0, c - 1) : prevReaction ? c : c + 1));

    react.mutate(
      { postId: post.postId, payload: { type } },
      {
        onSuccess: (res) => {
          const d = res.data;
          if (!d) return;
          setMyReaction(d.currentUserReaction ?? null);
          setCount(d.totalReactions ?? 0);
        },
        onError: () => {
          setMyReaction(prevReaction);
          setCount(prevCount);
        },
      },
    );
  };

  const openAuthor = () => router.push({ pathname: "/user/[id]", params: { id: author.userId } });

  const openMore = () => {
    if (!isMine) return Alert.alert("Bài viết", "Tính năng báo cáo sắp có.");
    Alert.alert("Bài viết của bạn", undefined, [
      {
        text: "Xóa bài viết",
        style: "destructive",
        onPress: () =>
          Alert.alert("Xóa bài viết?", "Không thể hoàn tác.", [
            { text: "Hủy", style: "cancel" },
            {
              text: "Xóa",
              style: "destructive",
              onPress: () =>
                remove.mutate(post.postId, { onError: (e) => Alert.alert("Lỗi", getErrorMessage(e)) }),
            },
          ]),
      },
      { text: "Đóng", style: "cancel" },
    ]);
  };

  const share = () => Share.share({ message: post.content || `Bài viết của ${authorName}` });

  const longText = (post.content?.length ?? 0) > 280 && !expanded;

  return (
    <View style={s.card}>
      {/* Header */}
      <View style={s.header}>
        <Pressable onPress={openAuthor}>
          <AuthImage path={fileUrl(author.avatarFileId)} style={s.avatar} />
        </Pressable>
        <View style={{ flex: 1 }}>
          <Text style={s.author} onPress={openAuthor}>{authorName}</Text>
          <View style={s.metaRow}>
            <Text style={s.meta}>{formatRelativeTime(post.createdAt)} · </Text>
            <Feather name={VISIBILITY_ICON[post.visibility] ?? "globe"} size={12} color="#65676b" />
          </View>
        </View>
        <Pressable hitSlop={10} onPress={openMore} style={s.iconBtn}>
          <Feather name="more-horizontal" size={20} color="#65676b" />
        </Pressable>
      </View>

      {/* Nội dung */}
      {!!post.content && (
        <Text style={s.content}>
          {longText ? `${post.content.slice(0, 280)}… ` : post.content}
          {longText && <Text style={s.more} onPress={() => setExpanded(true)}>Xem thêm</Text>}
        </Text>
      )}

      {/* Ảnh / video */}
      {first && (
        <View>
          {first.type === "IMAGE" ? (
            <AuthImage path={fileUrl(first.fileId)} style={s.media} />
          ) : (
            <View style={[s.media, s.videoBox]}>
              <Feather name="play-circle" size={56} color="#fff" />
            </View>
          )}
          {media.length > 1 && (
            <View style={s.moreMedia}>
              <Text style={s.moreMediaText}>+{media.length - 1}</Text>
            </View>
          )}
        </View>
      )}

      {/* Thống kê */}
      {(count > 0 || post.commentCount > 0 || post.shareCount > 0) && (
        <View style={s.stats}>
          <View style={s.statsLeft}>
            {shownTop.map((r, i) => (
              <Text key={r.type} style={[s.statEmoji, { marginLeft: i ? -4 : 0 }]}>{r.emoji}</Text>
            ))}
            {count > 0 && <Text style={s.statText}>{count}</Text>}
          </View>
          <Text style={s.statText}>
            {post.commentCount > 0 ? `${post.commentCount} bình luận` : ""}
            {post.commentCount > 0 && post.shareCount > 0 ? " · " : ""}
            {post.shareCount > 0 ? `${post.shareCount} lượt chia sẻ` : ""}
          </Text>
        </View>
      )}

      {/* Nút hành động */}
      <View style={s.actions}>
        <Pressable
          style={({ pressed }) => [s.action, pressed && s.pressed]}
          onPress={() => handleReact(myReaction ?? ReactionType.LIKE)}
          onLongPress={() => setPicker(true)}
          delayLongPress={250}
        >
          {active && active.type !== ReactionType.LIKE ? (
            <Text style={s.actionEmoji}>{active.emoji}</Text>
          ) : (
            <Feather name="thumbs-up" size={18} color={active ? BRAND : "#65676b"} />
          )}
          <Text style={[s.actionText, active && { color: active.color }]}>{active?.label ?? "Thích"}</Text>
        </Pressable>

        <Pressable
          style={({ pressed }) => [s.action, pressed && s.pressed]}
          onPress={() => Alert.alert("Bình luận", "Màn bình luận sẽ có ở bước sau.")}
        >
          <Feather name="message-circle" size={18} color="#65676b" />
          <Text style={s.actionText}>Bình luận</Text>
        </Pressable>

        <Pressable style={({ pressed }) => [s.action, pressed && s.pressed]} onPress={share}>
          <Feather name="share-2" size={18} color="#65676b" />
          <Text style={s.actionText}>Chia sẻ</Text>
        </Pressable>
      </View>

      {/* Thanh chọn cảm xúc (nhấn giữ nút Thích) */}
      {picker && (
        <>
          <Pressable style={StyleSheet.absoluteFill} onPress={() => setPicker(false)} />
          <View style={s.picker}>
            {REACTIONS.map((r) => (
              <Pressable key={r.type} onPress={() => handleReact(r.type)} hitSlop={4}>
                <Text style={[s.pickerEmoji, myReaction === r.type && s.pickerActive]}>{r.emoji}</Text>
              </Pressable>
            ))}
          </View>
        </>
      )}
    </View>
  );
}

const s = StyleSheet.create({
  card: { backgroundColor: "#fff" },
  header: { flexDirection: "row", alignItems: "center", gap: 10, paddingHorizontal: 12, paddingTop: 12, paddingBottom: 8 },
  avatar: { width: 42, height: 42, borderRadius: 21, backgroundColor: "#e2e8f0", borderWidth: 2, borderColor: BRAND },
  author: { fontSize: 16, fontWeight: "700", color: "#050505" },
  metaRow: { flexDirection: "row", alignItems: "center" },
  meta: { fontSize: 13, color: "#65676b" },
  iconBtn: { padding: 4 },
  content: { fontSize: 16, lineHeight: 22, color: "#050505", paddingHorizontal: 12, paddingBottom: 10 },
  more: { color: "#65676b", fontWeight: "600" },
  media: { width: "100%", aspectRatio: 1, backgroundColor: "#e4e6eb" },
  videoBox: { backgroundColor: "#000", alignItems: "center", justifyContent: "center" },
  moreMedia: { position: "absolute", right: 10, bottom: 10, backgroundColor: "rgba(0,0,0,0.6)", borderRadius: 12, paddingHorizontal: 10, paddingVertical: 4 },
  moreMediaText: { color: "#fff", fontWeight: "700" },
  stats: { flexDirection: "row", justifyContent: "space-between", alignItems: "center", paddingHorizontal: 12, paddingVertical: 10 },
  statsLeft: { flexDirection: "row", alignItems: "center" },
  statEmoji: { fontSize: 16 },
  statText: { fontSize: 14, color: "#65676b", marginLeft: 4 },
  actions: { flexDirection: "row", borderTopWidth: StyleSheet.hairlineWidth, borderTopColor: "#ced0d4", marginHorizontal: 12, paddingVertical: 4 },
  action: { flex: 1, flexDirection: "row", gap: 6, alignItems: "center", justifyContent: "center", paddingVertical: 8, borderRadius: 6 },
  actionEmoji: { fontSize: 17 },
  actionText: { fontSize: 15, fontWeight: "600", color: "#65676b" },
  pressed: { backgroundColor: "#f0f2f5" },
  picker: {
    position: "absolute", left: 12, bottom: 52, flexDirection: "row", gap: 6,
    backgroundColor: "#fff", borderRadius: 30, paddingHorizontal: 10, paddingVertical: 6,
    shadowColor: "#000", shadowOpacity: 0.2, shadowRadius: 8, shadowOffset: { width: 0, height: 2 }, elevation: 6,
  },
  pickerEmoji: { fontSize: 30 },
  pickerActive: { transform: [{ scale: 1.25 }] },
});