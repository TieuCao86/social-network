import { useEffect, useState } from "react";
import {
  ActivityIndicator, Alert, Image, Pressable, ScrollView, StyleSheet, Text, TextInput, View,
} from "react-native";
import { Feather } from "@expo/vector-icons";
import * as ImagePicker from "expo-image-picker";
import * as ImageManipulator from "expo-image-manipulator";
import { router, Stack, useLocalSearchParams } from "expo-router";
import { getErrorMessage, type MediaDraft, type PostVisibility } from "@social/shared";

import { post, profile } from "../../api/client";
import { AuthImage } from "../../components/ui/AuthImage";

const BRAND = "#0d9488";
const MAX_FILES = 10;
const MAX_VIDEO_BYTES = 50 * 1024 * 1024;

const VISIBILITY: { value: PostVisibility; label: string; icon: "globe" | "users" | "lock" }[] = [
  { value: "PUBLIC", label: "Công khai", icon: "globe" },
  { value: "FRIENDS", label: "Bạn bè", icon: "users" },
  { value: "PRIVATE", label: "Chỉ mình tôi", icon: "lock" },
];

/** previewUri: file trên máy; previewPath: media có sẵn trên server */
type Draft = MediaDraft & { previewUri?: string; previewPath?: string };

export default function CreatePostScreen() {
  const { photo, postId } = useLocalSearchParams<{ photo?: string; postId?: string }>();
  const isEdit = !!postId;

  const { data: me } = profile.useMyProfile();
  const editing = post.usePost(postId);
  const create = post.useCreatePost();
  const update = post.useUpdatePost();
  const media = post.useUploadMedia();

  const [content, setContent] = useState("");
  const [visIndex, setVisIndex] = useState(0);
  const [drafts, setDrafts] = useState<Draft[]>([]);
  const [initialized, setInitialized] = useState(!isEdit);

  // Chế độ sửa: điền sẵn dữ liệu 1 lần khi tải xong
  useEffect(() => {
    if (!isEdit || initialized || !editing.data) return;
    const p = editing.data;
    setContent(p.content ?? "");
    setVisIndex(Math.max(0, VISIBILITY.findIndex((v) => v.value === p.visibility)));
    setDrafts(
      [...p.mediaList]
        .sort((a, b) => a.sortOrder - b.sortOrder)
        .map((m) => ({ key: m.mediaId, kind: m.type === "VIDEO" ? "VIDEO" : "IMAGE", fileId: m.fileId, previewPath: m.url })),
    );
    setInitialized(true);
  }, [isEdit, initialized, editing.data]);

  const busy = media.uploading || create.isPending || update.isPending;
  const canPost = initialized && (content.trim().length > 0 || drafts.length > 0) && !busy;
  const vis = VISIBILITY[visIndex];

  const pickMedia = async () => {
    const room = MAX_FILES - drafts.length;
    if (room <= 0) return Alert.alert("Đã đủ", `Tối đa ${MAX_FILES} ảnh/video mỗi bài.`);

    const perm = await ImagePicker.requestMediaLibraryPermissionsAsync();
    if (!perm.granted) return Alert.alert("Cần quyền truy cập ảnh", "Hãy cấp quyền trong Cài đặt.");

    const res = await ImagePicker.launchImageLibraryAsync({
      mediaTypes: ["images", "videos"],
      allowsMultipleSelection: true,
      selectionLimit: room,
      quality: 1,
    });
    if (res.canceled) return;

    const next: Draft[] = [];
    for (const a of res.assets.slice(0, room)) {
      const key = `${a.assetId ?? a.uri}-${Math.random().toString(36).slice(2)}`;

      if (a.type === "video") {
        if (a.fileSize && a.fileSize > MAX_VIDEO_BYTES) {
          Alert.alert("Video quá lớn", `"${a.fileName ?? "video"}" vượt quá 50MB.`);
          continue;
        }
        next.push({
          key,
          kind: "VIDEO",
          file: { uri: a.uri, name: a.fileName ?? "video.mp4", type: a.mimeType ?? "video/mp4" },
          previewUri: a.uri,
        });
      } else {
        // Ảnh: thu nhỏ + ép JPEG (tránh HEIC, giảm dung lượng)
        const out = await ImageManipulator.manipulateAsync(
          a.uri,
          [{ resize: { width: 1600 } }],
          { compress: 0.85, format: ImageManipulator.SaveFormat.JPEG },
        );
        next.push({ key, kind: "IMAGE", file: { uri: out.uri, name: "photo.jpg", type: "image/jpeg" }, previewUri: out.uri });
      }
    }
    setDrafts((d) => [...d, ...next]);
  };

  // Bấm "Ảnh" ở bảng tin → mở thư viện ngay
  useEffect(() => {
    if (photo === "1") pickMedia();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const submit = async () => {
    try {
      const mediaList = await media.upload(drafts);
      const body = { content: content.trim() || undefined, visibility: vis.value, mediaList };

      if (isEdit && postId) await update.mutateAsync({ postId, body });
      else await create.mutateAsync(body);

      router.back();
    } catch (err) {
      if ((err as { name?: string })?.name === "CanceledError") return;
      Alert.alert(isEdit ? "Lưu thất bại" : "Đăng bài thất bại", getErrorMessage(err));
    }
  };

  if (isEdit && editing.isError) {
    return <Text style={s.notFound}>Không tìm thấy bài viết để sửa.</Text>;
  }

  return (
    <>
      <Stack.Screen
        options={{
          title: isEdit ? "Sửa bài viết" : "Tạo bài viết",
          headerRight: () => (
            <Pressable onPress={submit} disabled={!canPost} style={[s.postBtn, !canPost && s.postBtnOff]}>
              {busy ? <ActivityIndicator color="#fff" size="small" /> : <Text style={s.postBtnText}>{isEdit ? "Lưu" : "Đăng"}</Text>}
            </Pressable>
          ),
        }}
      />

      {!initialized ? (
        <ActivityIndicator style={{ marginTop: 40 }} color={BRAND} />
      ) : (
        <ScrollView style={s.screen} contentContainerStyle={{ padding: 12, gap: 12 }} keyboardShouldPersistTaps="handled">
          <View style={s.userRow}>
            <AuthImage path={me?.avatarUrl} style={s.avatar} />
            <View style={{ gap: 4 }}>
              <Text style={s.name}>{me?.fullName || me?.username}</Text>
              <Pressable style={s.visChip} disabled={busy} onPress={() => setVisIndex((i) => (i + 1) % VISIBILITY.length)}>
                <Feather name={vis.icon} size={12} color="#050505" />
                <Text style={s.visText}>{vis.label}</Text>
                <Feather name="chevron-down" size={12} color="#050505" />
              </Pressable>
            </View>
          </View>

          <TextInput
            style={s.input}
            placeholder="Bạn đang nghĩ gì?"
            placeholderTextColor="#65676b"
            multiline
            autoFocus={!isEdit && photo !== "1"}
            value={content}
            onChangeText={setContent}
            maxLength={5000}
            editable={!busy}
          />

          {drafts.length > 0 && (
            <View style={s.grid}>
              {drafts.map((d) => {
                const pct = media.progress[d.key];
                const uploadingThis = media.uploading && !!d.file && (pct ?? 0) < 100;
                return (
                  <View key={d.key} style={s.tile}>
                    {d.kind === "VIDEO" ? (
                      <View style={[StyleSheet.absoluteFill, s.videoBox]}>
                        <Feather name="video" size={28} color="#fff" />
                      </View>
                    ) : d.previewUri ? (
                      <Image source={{ uri: d.previewUri }} style={StyleSheet.absoluteFill} />
                    ) : (
                      <AuthImage path={d.previewPath} style={StyleSheet.absoluteFill} />
                    )}

                    {uploadingThis && (
                      <View style={s.progress}>
                        <ActivityIndicator color="#fff" />
                        <Text style={s.progressText}>{pct ?? 0}%</Text>
                      </View>
                    )}

                    {!busy && (
                      <Pressable style={s.remove} onPress={() => setDrafts((ds) => ds.filter((x) => x.key !== d.key))}>
                        <Feather name="x" size={16} color="#050505" />
                      </Pressable>
                    )}
                  </View>
                );
              })}
            </View>
          )}
        </ScrollView>
      )}

      <View style={s.bottomBar}>
        <Pressable style={s.addBtn} onPress={pickMedia} disabled={busy || drafts.length >= MAX_FILES}>
          <Feather name="image" size={20} color="#45bd62" />
          <Text style={s.addText}>Ảnh/video ({drafts.length}/{MAX_FILES})</Text>
        </Pressable>
        {media.uploading && (
          <Pressable onPress={media.cancel} hitSlop={8}>
            <Text style={s.cancel}>Hủy tải</Text>
          </Pressable>
        )}
      </View>
    </>
  );
}

const FILL = { position: "absolute", top: 0, right: 0, bottom: 0, left: 0 } as const;

const s = StyleSheet.create({
  screen: { flex: 1, backgroundColor: "#fff" },
  notFound: { textAlign: "center", marginTop: 40, color: "#65676b" },
  userRow: { flexDirection: "row", alignItems: "center", gap: 10 },
  avatar: { width: 44, height: 44, borderRadius: 22, backgroundColor: "#e2e8f0" },
  name: { fontSize: 16, fontWeight: "700", color: "#050505" },
  visChip: { flexDirection: "row", alignItems: "center", gap: 4, alignSelf: "flex-start", backgroundColor: "#e4e6eb", borderRadius: 6, paddingHorizontal: 8, paddingVertical: 3 },
  visText: { fontSize: 12, fontWeight: "600", color: "#050505" },
  input: { fontSize: 20, minHeight: 120, textAlignVertical: "top", color: "#050505" },

  grid: { flexDirection: "row", flexWrap: "wrap", gap: 6 },
  tile: { width: "32%", aspectRatio: 1, borderRadius: 8, overflow: "hidden", backgroundColor: "#e4e6eb" },
  videoBox: { backgroundColor: "#000", alignItems: "center", justifyContent: "center" },
  progress: { ...FILL, backgroundColor: "rgba(0,0,0,0.5)", alignItems: "center", justifyContent: "center", gap: 4 },
  progressText: { color: "#fff", fontWeight: "700" },
  remove: { position: "absolute", top: 4, right: 4, width: 26, height: 26, borderRadius: 13, backgroundColor: "rgba(255,255,255,0.9)", alignItems: "center", justifyContent: "center" },

  postBtn: { backgroundColor: BRAND, borderRadius: 6, paddingHorizontal: 14, paddingVertical: 6, minWidth: 60, alignItems: "center" },
  postBtnOff: { backgroundColor: "#bcc0c4" },
  postBtnText: { color: "#fff", fontWeight: "700" },

  bottomBar: { flexDirection: "row", alignItems: "center", justifyContent: "space-between", padding: 14, borderTopWidth: StyleSheet.hairlineWidth, borderTopColor: "#ced0d4", backgroundColor: "#fff" },
  addBtn: { flexDirection: "row", alignItems: "center", gap: 10 },
  addText: { fontSize: 15, fontWeight: "600", color: "#050505" },
  cancel: { color: "#e42645", fontWeight: "600" },
});