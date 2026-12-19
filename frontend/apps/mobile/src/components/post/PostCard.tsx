import { useState, type ComponentProps } from "react";
import { Alert, Pressable, Share, StyleSheet, Text, View } from "react-native";
import { Feather } from "@expo/vector-icons";
import { router } from "expo-router";
import {
  formatRelativeTime,
  getErrorMessage,
  ReactionType,
  type MediaItemResponse,
  type PostResponse,
  type PostVisibility,
} from "@social/shared";

import { post as postHooks } from "../../api/client";
import { AuthImage } from "../ui/AuthImage";
import { Avatar } from "../ui/Avatar";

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

const VISIBILITY_ICON: Record<PostVisibility, IconName> = { PUBLIC: "globe", FRIENDS: "users", PRIVATE: "lock" };

function MediaTile({ m, style }: { m: MediaItemResponse; style: object }) {
  if (m.type === "VIDEO") {
    return (
      <View style={[style, s.videoBox]}>
        <Feather name="play-circle" size={48} color="#fff" />
      </View>
    );
  }
  return <AuthImage path={m.url} style={style} />;
}

function MediaGrid({ media, onPress }: { media: MediaItemResponse[]; onPress: () => void }) {
  if (!media.length) return null;

  const sorted = [...media].sort((a, b) => a.sortOrder - b.sortOrder);
  if (sorted.length === 1) {
    return (
      <Pressable onPress={onPress}>
        <MediaTile m={sorted[0]} style={s.single} />
      </Pressable>
    );
  }

  const shown = sorted.slice(0, 4);
  const extra = sorted.length - shown.length;

  return (
    <Pressable style={s.grid} onPress={onPress}>
      {shown.map((m, i) => {
        // 2 ảnh: 2 ô ngang; 3 ảnh: 1 ô rộng + 2 ô; 4+: lưới 2x2
        const cell = sorted.length === 3 && i === 0 ? s.wide : s.half;
        return (
          <View key={m.mediaId} style={cell}>
            <MediaTile m={m} style={StyleSheet.absoluteFill} />
            {i === 3 && extra > 0 && (
              <View style={s.extra}>
                <Text style={s.extraText}>+{extra}</Text>
              </View>
            )}
          </View>
        );
      })}
    </Pressable>
  );
}

type Props = {
  post: PostResponse;
  currentUserId?: string;
  /** Mặc định mở màn chi tiết; ở màn chi tiết thì truyền hàm focus ô nhập */
  onCommentPress?: () => void;
};

export function PostCard({ post, currentUserId, onCommentPress }: Props) {
  const [picker, setPicker] = useState(false);
  const [expanded, setExpanded] = useState(false);

  const react = postHooks.useReactToPost();
  const remove = postHooks.useDeletePost();

  const author = post.author;
  const authorName = author.fullName || author.username;
  const isMine = !!currentUserId && currentUserId === author.userId;

  const active = REACTIONS.find((r) => r.type === post.currentUserReaction);
  const top = (post.topReactions ?? [])
    .map((t) => REACTIONS.find((r) => r.type === t))
    .filter((r): r is (typeof REACTIONS)[number] => !!r);
  const shownTop = top.length ? top : active ? [active] : [];

  const openDetail = () => router.push({ pathname: "/post/[id]", params: { id: post.postId } });
  const openComments = onCommentPress ?? openDetail;
  const openAuthor = () => router.push({ pathname: "/user/[id]", params: { id: author.userId } });

  const reactWith = (type: ReactionType) => {
    setPicker(false);
    react.mutate({ postId: post.postId, payload: { type } });
  };

  const openMore = () => {
    if (!isMine) {
      Alert.alert("Bài viết", undefined, [
        { text: "Chia sẻ", onPress: share },
        { text: "Đóng", style: "cancel" },
      ]);
      return;
    }
    Alert.alert("Bài viết của bạn", undefined, [
      { text: "Chỉnh sửa", onPress: () => router.push({ pathname: "/create-post", params: { postId: post.postId } }) },
      {
        text: "Xóa bài viết",
        style: "destructive",
        onPress: () =>
          Alert.alert("Xóa bài viết?", "Không thể hoàn tác.", [
            { text: "Hủy", style: "cancel" },
            {
              text: "Xóa",
              style: "destructive",
              onPress: () => remove.mutate(post.postId, { onError: (e) => Alert.alert("Lỗi", getErrorMessage(e)) }),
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
      <View style={s.header}>
        <Pressable onPress={openAuthor}>
          <Avatar path={author.avatarUrl} name={authorName} size={42} />
        </Pressable>
        <View style={{ flex: 1 }}>
          <Text style={s.author} onPress={openAuthor}>{authorName}</Text>
          <View style={s.metaRow}>
            <Text style={s.meta} onPress={openDetail}>{formatRelativeTime(post.createdAt)}</Text>
            {post.updatedAt !== post.createdAt && <Text style={s.meta}> · Đã sửa</Text>}
            <Text style={s.meta}> · </Text>
            <Feather name={VISIBILITY_ICON[post.visibility] ?? "globe"} size={12} color="#65676b" />
          </View>
        </View>
        <Pressable hitSlop={10} onPress={openMore} style={s.iconBtn}>
          <Feather name="more-horizontal" size={20} color="#65676b" />
        </Pressable>
      </View>

      {!!post.content && (
        <Text style={s.content}>
          {longText ? `${post.content.slice(0, 280)}… ` : post.content}
          {longText && <Text style={s.more} onPress={() => setExpanded(true)}>Xem thêm</Text>}
        </Text>
      )}

      <MediaGrid media={post.mediaList ?? []} onPress={openDetail} />

      {(post.totalReactions > 0 || post.commentCount > 0) && (
        <View style={s.stats}>
          <View style={s.statsLeft}>
            {shownTop.map((r, i) => (
              <Text key={r.type} style={[s.statEmoji, { marginLeft: i ? -4 : 0 }]}>{r.emoji}</Text>
            ))}
            {post.totalReactions > 0 && <Text style={s.statText}>{post.totalReactions}</Text>}
          </View>
          {post.commentCount > 0 && (
            <Text style={s.statText} onPress={openComments}>{post.commentCount} bình luận</Text>
          )}
        </View>
      )}

      <View style={s.actions}>
        <Pressable
          style={({ pressed }) => [s.action, pressed && s.pressed]}
          onPress={() => reactWith(post.currentUserReaction ?? ReactionType.LIKE)}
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

        <Pressable style={({ pressed }) => [s.action, pressed && s.pressed]} onPress={openComments}>
          <Feather name="message-circle" size={18} color="#65676b" />
          <Text style={s.actionText}>Bình luận</Text>
        </Pressable>

        <Pressable style={({ pressed }) => [s.action, pressed && s.pressed]} onPress={share}>
          <Feather name="share-2" size={18} color="#65676b" />
          <Text style={s.actionText}>Chia sẻ</Text>
        </Pressable>
      </View>

      {picker && (
        <>
          <Pressable style={StyleSheet.absoluteFill} onPress={() => setPicker(false)} />
          <View style={s.picker}>
            {REACTIONS.map((r) => (
              <Pressable key={r.type} onPress={() => reactWith(r.type)} hitSlop={4}>
                <Text style={[s.pickerEmoji, post.currentUserReaction === r.type && s.pickerActive]}>{r.emoji}</Text>
              </Pressable>
            ))}
          </View>
        </>
      )}
    </View>
  );
}

const FILL = { position: "absolute", top: 0, right: 0, bottom: 0, left: 0 } as const;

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

  single: { width: "100%", aspectRatio: 1, backgroundColor: "#e4e6eb" },
  grid: { flexDirection: "row", flexWrap: "wrap", gap: 2, backgroundColor: "#fff" },
  half: { width: "49.7%", aspectRatio: 1, backgroundColor: "#e4e6eb", overflow: "hidden" },
  wide: { width: "100%", aspectRatio: 2, backgroundColor: "#e4e6eb", overflow: "hidden" },
  videoBox: { backgroundColor: "#000", alignItems: "center", justifyContent: "center" },
  extra: { ...FILL, backgroundColor: "rgba(0,0,0,0.5)", alignItems: "center", justifyContent: "center" },
  extraText: { color: "#fff", fontSize: 30, fontWeight: "800" },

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