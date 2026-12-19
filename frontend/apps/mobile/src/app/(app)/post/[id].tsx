import { useRef, useState } from "react";
import {
  ActivityIndicator, Alert, FlatList, KeyboardAvoidingView, Platform,
  Pressable, StyleSheet, Text, TextInput, View,
} from "react-native";
import { Feather } from "@expo/vector-icons";
import { useLocalSearchParams } from "expo-router";
import { useHeaderHeight } from "expo-router/react-navigation";
import {
  formatRelativeTime,
  getErrorMessage,
  type CommentResponse,
  type PendingComment,
} from "@social/shared";

import { comment, post, profile } from "../../../api/client";
import { PostCard } from "../../../components/post/PostCard";
import { AuthImage } from "../../../components/ui/AuthImage";

const BRAND = "#0d9488";
const fileUrl = (id?: string | null) => (id ? `/api/files/${id}` : null);

type Actions = {
  meId?: string;
  onReply: (target: CommentResponse) => void;
  onDelete: (c: CommentResponse) => void;
};

function CommentBubble({ c, small, actions }: { c: CommentResponse; small?: boolean } & { actions: Actions }) {
  const pending = (c as PendingComment).pending;
  const isMine = actions.meId === c.author.userId;

  return (
    <View style={[s.row, small && s.rowSmall, pending && { opacity: 0.6 }]}>
      <AuthImage path={fileUrl(c.author.avatarFileId)} style={small ? s.avatarSmall : s.avatar} />
      <View style={{ flex: 1 }}>
        <View style={s.bubble}>
          <Text style={s.name}>{c.author.fullName || c.author.username}</Text>
          {!!c.content && <Text style={s.text}>{c.content}</Text>}
        </View>
        <View style={s.meta}>
          <Text style={s.metaText}>{pending ? "Đang gửi…" : formatRelativeTime(c.createdAt)}</Text>
          {!pending && (
            <Text style={s.metaAction} onPress={() => actions.onReply(c)}>Trả lời</Text>
          )}
          {!pending && isMine && (
            <Text style={s.metaAction} onPress={() => actions.onDelete(c)}>Xóa</Text>
          )}
        </View>
      </View>
    </View>
  );
}

function Replies({ parent, actions }: { parent: CommentResponse; actions: Actions }) {
  const [open, setOpen] = useState(false);
  const q = comment.useInfiniteReplies(parent.commentId, 10, open);
  const replies = q.data?.pages.flatMap((p) => p.content) ?? [];

  if (parent.replyCount === 0 && replies.length === 0) return null;

  if (!open) {
    return (
      <Pressable style={s.showReplies} onPress={() => setOpen(true)}>
        <Feather name="corner-down-right" size={14} color="#65676b" />
        <Text style={s.showRepliesText}>Xem {parent.replyCount} phản hồi</Text>
      </Pressable>
    );
  }

  return (
    <View>
      {replies.map((r) => (
        <CommentBubble key={r.commentId} c={r} small actions={actions} />
      ))}
      {q.isFetching && <ActivityIndicator style={{ marginLeft: 56 }} color={BRAND} />}
      {q.hasNextPage && !q.isFetchingNextPage && (
        <Text style={[s.showRepliesText, { marginLeft: 56, marginBottom: 6 }]} onPress={() => q.fetchNextPage()}>
          Xem thêm phản hồi
        </Text>
      )}
    </View>
  );
}

export default function PostDetailScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const headerHeight = useHeaderHeight();
  const inputRef = useRef<TextInput>(null);

  const me = profile.useMyProfile();
  const postQ = post.usePost(id);
  const comments = comment.useInfiniteComments(id ?? "", 15);
  const create = comment.useCreateComment();
  const remove = comment.useDeleteComment();

  const [text, setText] = useState("");
  const [replyTo, setReplyTo] = useState<CommentResponse | null>(null);

  const list = comments.data?.pages.flatMap((p) => p.content) ?? [];

  const actions: Actions = {
    meId: me.data?.userId,
    // Facebook chỉ có 2 cấp: trả lời 1 phản hồi = trả lời comment gốc của nó, kèm @tên
    onReply: (target) => {
      const root = target.parentId ? list.find((c) => c.commentId === target.parentId) ?? target : target;
      setReplyTo(root);
      if (target.parentId) setText(`@${target.author.username} `);
      inputRef.current?.focus();
    },
    onDelete: (c) =>
      Alert.alert("Xóa bình luận?", undefined, [
        { text: "Hủy", style: "cancel" },
        {
          text: "Xóa",
          style: "destructive",
          onPress: () =>
            remove.mutate(
              { commentId: c.commentId, postId: c.postId, parentId: c.parentId },
              { onError: (e) => Alert.alert("Lỗi", getErrorMessage(e)) },
            ),
        },
      ]),
  };

  const send = () => {
    const content = text.trim();
    if (!content || !id) return;
    create.mutate(
      { postId: id, payload: { content, parentId: replyTo?.commentId } },
      { onError: (e) => Alert.alert("Không gửi được", getErrorMessage(e)) },
    );
    setText("");
    setReplyTo(null);
  };

  if (postQ.isLoading) return <ActivityIndicator style={{ marginTop: 40 }} color={BRAND} />;
  if (postQ.isError || !postQ.data) {
    return <Text style={s.notFound}>Bài viết không tồn tại hoặc bạn không có quyền xem.</Text>;
  }

  return (
    <KeyboardAvoidingView
      style={s.screen}
      behavior={Platform.OS === "ios" ? "padding" : undefined}
      keyboardVerticalOffset={headerHeight}
    >
      <FlatList
        data={list}
        keyExtractor={(c) => c.commentId}
        keyboardShouldPersistTaps="handled"
        ListHeaderComponent={
          <View style={s.postWrap}>
            <PostCard
              post={postQ.data}
              currentUserId={me.data?.userId}
              onCommentPress={() => inputRef.current?.focus()}
            />
          </View>
        }
        renderItem={({ item }) => (
          <View>
            <CommentBubble c={item} actions={actions} />
            <Replies parent={item} actions={actions} />
          </View>
        )}
        ListEmptyComponent={
          comments.isLoading ? (
            <ActivityIndicator style={{ marginTop: 20 }} color={BRAND} />
          ) : (
            <Text style={s.empty}>Chưa có bình luận nào. Hãy là người đầu tiên!</Text>
          )
        }
        ListFooterComponent={comments.isFetchingNextPage ? <ActivityIndicator style={{ margin: 12 }} color={BRAND} /> : null}
        onEndReachedThreshold={0.4}
        onEndReached={() => comments.hasNextPage && !comments.isFetchingNextPage && comments.fetchNextPage()}
        contentContainerStyle={{ paddingBottom: 12 }}
      />

      {/* Ô nhập */}
      <View style={s.inputBar}>
        {replyTo && (
          <View style={s.replyingTo}>
            <Text style={s.replyingText}>
              Đang trả lời <Text style={{ fontWeight: "700" }}>{replyTo.author.fullName || replyTo.author.username}</Text>
            </Text>
            <Pressable hitSlop={8} onPress={() => { setReplyTo(null); setText(""); }}>
              <Feather name="x" size={16} color="#65676b" />
            </Pressable>
          </View>
        )}
        <View style={s.inputRow}>
          <AuthImage path={me.data?.avatarUrl} style={s.avatarSmall} />
          <TextInput
            ref={inputRef}
            style={s.input}
            placeholder={replyTo ? "Viết phản hồi…" : "Viết bình luận…"}
            placeholderTextColor="#65676b"
            value={text}
            onChangeText={setText}
            multiline
            maxLength={2000}
          />
          <Pressable onPress={send} disabled={!text.trim()} hitSlop={8}>
            <Feather name="send" size={22} color={text.trim() ? BRAND : "#bcc0c4"} />
          </Pressable>
        </View>
      </View>
    </KeyboardAvoidingView>
  );
}

const s = StyleSheet.create({
  screen: { flex: 1, backgroundColor: "#fff" },
  notFound: { textAlign: "center", marginTop: 40, color: "#65676b", paddingHorizontal: 24 },
  postWrap: { borderBottomWidth: 8, borderBottomColor: "#c9ccd1", marginBottom: 8 },
  empty: { textAlign: "center", color: "#65676b", padding: 24 },

  row: { flexDirection: "row", gap: 8, paddingHorizontal: 12, paddingVertical: 4 },
  rowSmall: { paddingLeft: 56 },
  avatar: { width: 36, height: 36, borderRadius: 18, backgroundColor: "#e2e8f0" },
  avatarSmall: { width: 28, height: 28, borderRadius: 14, backgroundColor: "#e2e8f0" },
  bubble: { backgroundColor: "#f0f2f5", borderRadius: 16, paddingHorizontal: 12, paddingVertical: 8, alignSelf: "flex-start", maxWidth: "100%" },
  name: { fontWeight: "700", fontSize: 13, color: "#050505" },
  text: { fontSize: 15, color: "#050505", marginTop: 1 },
  meta: { flexDirection: "row", gap: 14, paddingLeft: 12, paddingTop: 3 },
  metaText: { fontSize: 12, color: "#65676b" },
  metaAction: { fontSize: 12, color: "#65676b", fontWeight: "700" },

  showReplies: { flexDirection: "row", alignItems: "center", gap: 6, marginLeft: 56, marginBottom: 6 },
  showRepliesText: { fontSize: 13, fontWeight: "700", color: "#65676b" },

  inputBar: { borderTopWidth: StyleSheet.hairlineWidth, borderTopColor: "#ced0d4", backgroundColor: "#fff" },
  replyingTo: { flexDirection: "row", justifyContent: "space-between", alignItems: "center", paddingHorizontal: 14, paddingTop: 8 },
  replyingText: { fontSize: 13, color: "#65676b" },
  inputRow: { flexDirection: "row", alignItems: "flex-end", gap: 8, padding: 10 },
  input: { flex: 1, maxHeight: 120, backgroundColor: "#f0f2f5", borderRadius: 20, paddingHorizontal: 14, paddingVertical: 8, fontSize: 15, color: "#050505" },
});