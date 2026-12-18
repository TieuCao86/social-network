import { useEffect, useState } from "react";
import { ActivityIndicator, Alert, Image, Pressable, ScrollView, StyleSheet, Text, TextInput, View } from "react-native";
import { Feather } from "@expo/vector-icons";
import * as ImagePicker from "expo-image-picker";
import * as ImageManipulator from "expo-image-manipulator";
import { router, Stack, useLocalSearchParams } from "expo-router";
import { getErrorMessage, type PostVisibility } from "@social/shared";

import { post, profile } from "../../api/client";
import { AuthImage } from "../../components/ui/AuthImage";

const BRAND = "#0d9488";

const VISIBILITY: { value: PostVisibility; label: string; icon: "globe" | "users" | "lock" }[] = [
  { value: "PUBLIC", label: "Công khai", icon: "globe" },
  { value: "FRIENDS", label: "Bạn bè", icon: "users" },
  { value: "PRIVATE", label: "Chỉ mình tôi", icon: "lock" },
];

type LocalImage = { uri: string; name: string; type: string };

export default function CreatePostScreen() {
  const { photo } = useLocalSearchParams<{ photo?: string }>();
  const { data: me } = profile.useMyProfile();
  const upload = profile.useUploadFile();
  const create = post.useCreatePost();

  const [content, setContent] = useState("");
  const [visIndex, setVisIndex] = useState(0);
  const [image, setImage] = useState<LocalImage | null>(null);

  const busy = upload.isPending || create.isPending;
  const canPost = (content.trim().length > 0 || !!image) && !busy;
  const vis = VISIBILITY[visIndex];

  const pickImage = async () => {
    const perm = await ImagePicker.requestMediaLibraryPermissionsAsync();
    if (!perm.granted) return Alert.alert("Cần quyền truy cập ảnh", "Hãy cấp quyền trong Cài đặt.");

    const res = await ImagePicker.launchImageLibraryAsync({ mediaTypes: ["images"], quality: 1 });
    if (res.canceled) return;

    // Thu nhỏ + ép JPEG (tránh HEIC, giảm dung lượng)
    const out = await ImageManipulator.manipulateAsync(
      res.assets[0].uri,
      [{ resize: { width: 1600 } }],
      { compress: 0.85, format: ImageManipulator.SaveFormat.JPEG },
    );
    setImage({ uri: out.uri, name: "post.jpg", type: "image/jpeg" });
  };

  // Bấm "Ảnh" ở bảng tin → mở thư viện ngay
  useEffect(() => {
    if (photo === "1") pickImage();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const submit = async () => {
    try {
      let mediaList;
      if (image) {
        const uploaded = await upload.mutateAsync(image);
        mediaList = [{ fileId: uploaded.fileId, type: "IMAGE" as const }];
      }
      await create.mutateAsync({ content: content.trim() || undefined, visibility: vis.value, mediaList });
      router.back();
    } catch (err) {
      Alert.alert("Đăng bài thất bại", getErrorMessage(err));
    }
  };

  return (
    <>
      <Stack.Screen
        options={{
          headerRight: () => (
            <Pressable onPress={submit} disabled={!canPost} style={[s.postBtn, !canPost && s.postBtnOff]}>
              {busy ? <ActivityIndicator color="#fff" size="small" /> : <Text style={s.postBtnText}>Đăng</Text>}
            </Pressable>
          ),
        }}
      />

      <ScrollView style={s.screen} contentContainerStyle={{ padding: 12, gap: 12 }} keyboardShouldPersistTaps="handled">
        <View style={s.userRow}>
          <AuthImage path={me?.avatarUrl} style={s.avatar} />
          <View style={{ gap: 4 }}>
            <Text style={s.name}>{me?.fullName || me?.username}</Text>
            <Pressable style={s.visChip} onPress={() => setVisIndex((i) => (i + 1) % VISIBILITY.length)}>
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
          autoFocus={photo !== "1"}
          value={content}
          onChangeText={setContent}
          maxLength={5000}
        />

        {image && (
          <View>
            <Image source={{ uri: image.uri }} style={s.preview} />
            <Pressable style={s.removeImg} onPress={() => setImage(null)}>
              <Feather name="x" size={18} color="#050505" />
            </Pressable>
            {upload.isPending && <Text style={s.progress}>Đang tải ảnh… {upload.progress}%</Text>}
          </View>
        )}
      </ScrollView>

      <Pressable style={s.addBar} onPress={pickImage} disabled={busy}>
        <Feather name="image" size={20} color="#45bd62" />
        <Text style={s.addText}>{image ? "Đổi ảnh" : "Thêm ảnh"}</Text>
      </Pressable>
    </>
  );
}

const s = StyleSheet.create({
  screen: { flex: 1, backgroundColor: "#fff" },
  userRow: { flexDirection: "row", alignItems: "center", gap: 10 },
  avatar: { width: 44, height: 44, borderRadius: 22, backgroundColor: "#e2e8f0" },
  name: { fontSize: 16, fontWeight: "700", color: "#050505" },
  visChip: { flexDirection: "row", alignItems: "center", gap: 4, alignSelf: "flex-start", backgroundColor: "#e4e6eb", borderRadius: 6, paddingHorizontal: 8, paddingVertical: 3 },
  visText: { fontSize: 12, fontWeight: "600", color: "#050505" },
  input: { fontSize: 20, minHeight: 140, textAlignVertical: "top", color: "#050505" },
  preview: { width: "100%", aspectRatio: 1, borderRadius: 8, backgroundColor: "#e4e6eb" },
  removeImg: { position: "absolute", top: 8, right: 8, width: 32, height: 32, borderRadius: 16, backgroundColor: "rgba(255,255,255,0.9)", alignItems: "center", justifyContent: "center" },
  progress: { marginTop: 6, color: "#65676b", textAlign: "center" },
  postBtn: { backgroundColor: BRAND, borderRadius: 6, paddingHorizontal: 14, paddingVertical: 6, minWidth: 60, alignItems: "center" },
  postBtnOff: { backgroundColor: "#bcc0c4" },
  postBtnText: { color: "#fff", fontWeight: "700" },
  addBar: { flexDirection: "row", alignItems: "center", gap: 10, padding: 14, borderTopWidth: StyleSheet.hairlineWidth, borderTopColor: "#ced0d4", backgroundColor: "#fff" },
  addText: { fontSize: 15, fontWeight: "600", color: "#050505" },
});