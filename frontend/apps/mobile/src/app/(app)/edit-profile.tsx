// app/(app)/edit-profile.tsx
import * as ImagePicker from "expo-image-picker";
import * as ImageManipulator from "expo-image-manipulator";
import { router, Stack } from "expo-router";
import { Controller, useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { Alert, Pressable, ScrollView, StyleSheet, Text, TextInput, View } from "react-native";
import { getErrorMessage, profileSchema, toUpdateProfileRequest, type ProfileFormData, type UploadInput } from "@social/shared";
import { profile } from "../../api/client";
import { AuthImage } from "../../components/ui/AuthImage";

const PRESET = {
  avatar: { aspect: [1, 1] as [number, number], width: 512 },
  cover: { aspect: [3, 1] as [number, number], width: 1500 },
};

async function pickImage(kind: "avatar" | "cover"): Promise<UploadInput | null> {
  const perm = await ImagePicker.requestMediaLibraryPermissionsAsync();
  if (!perm.granted) {
    Alert.alert("Cần quyền truy cập ảnh", "Hãy cấp quyền trong Cài đặt.");
    return null;
  }

  const res = await ImagePicker.launchImageLibraryAsync({
    mediaTypes: ["images"],
    allowsEditing: true,                  // khung crop hệ thống
    aspect: PRESET[kind].aspect,          // Android tôn trọng; iOS luôn crop vuông/tự do
    quality: 1,
  });
  if (res.canceled) return null;

  // Thu nhỏ + ép về JPEG: tránh HEIC của iOS (backend chỉ nhận jpeg/png/webp/gif) và file quá nặng
  const out = await ImageManipulator.manipulateAsync(
    res.assets[0].uri,
    [{ resize: { width: PRESET[kind].width } }],
    { compress: 0.85, format: ImageManipulator.SaveFormat.JPEG },
  );

  return { uri: out.uri, name: `${kind}.jpg`, type: "image/jpeg" };
}

export default function EditProfileScreen() {
  const { data } = profile.useMyProfile();
  const update = profile.useUpdateProfile();
  const avatar = profile.useChangeProfileImage("avatar");
  const cover = profile.useChangeProfileImage("cover");

  const { control, handleSubmit, formState: { errors, isDirty } } = useForm<ProfileFormData>({
    resolver: zodResolver(profileSchema),
    values: {                               // "values" để form tự điền khi data tải xong
      fullName: data?.fullName ?? "",
      bio: data?.bio ?? "",
      website: data?.website ?? "",
      location: data?.location ?? "",
      birthDate: data?.birthDate ?? "",
    },
  });

  const changeImage = async (kind: "avatar" | "cover") => {
    const file = await pickImage(kind);
    if (!file) return;
    try {
      await (kind === "avatar" ? avatar : cover).change(file);
    } catch (err) {
      Alert.alert("Lỗi", getErrorMessage(err));
    }
  };

  const onSave = async (values: ProfileFormData) => {
    try {
      await update.mutateAsync(toUpdateProfileRequest(values));
      router.back();
    } catch (err) {
      Alert.alert("Lỗi", getErrorMessage(err));
    }
  };

  const input = (name: keyof ProfileFormData, label: string, opts: Partial<React.ComponentProps<typeof TextInput>> = {}) => (
    <View style={s.field}>
      <Text style={s.label}>{label}</Text>
      <Controller control={control} name={name} render={({ field }) => (
        <TextInput style={s.input} value={field.value ?? ""} onChangeText={field.onChange} {...opts} />
      )} />
      {errors[name] && <Text style={s.error}>{errors[name]?.message}</Text>}
    </View>
  );

  return (
    <>
      <Stack.Screen options={{
        headerShown: true, title: "Sửa hồ sơ",
        headerRight: () => (
          <Pressable disabled={!isDirty || update.isPending} onPress={handleSubmit(onSave)}>
            <Text style={{ color: isDirty ? "#0d9488" : "#94a3b8", fontWeight: "700" }}>
              {update.isPending ? "Đang lưu…" : "Lưu"}
            </Text>
          </Pressable>
        ),
      }} />

      <ScrollView contentContainerStyle={s.container}>
        <Pressable onPress={() => changeImage("cover")}>
          <AuthImage path={data?.coverUrl} style={s.cover} />
          <Text style={s.hint}>{cover.isPending ? `Đang tải ${cover.progress}%` : "Đổi ảnh bìa"}</Text>
        </Pressable>

        <Pressable onPress={() => changeImage("avatar")} style={{ alignItems: "center" }}>
          <AuthImage path={data?.avatarUrl} style={s.avatar} />
          <Text style={s.hint}>{avatar.isPending ? `Đang tải ${avatar.progress}%` : "Đổi ảnh đại diện"}</Text>
        </Pressable>

        {input("fullName", "Họ tên")}
        {input("bio", "Tiểu sử", { multiline: true, numberOfLines: 3 })}
        {input("website", "Website", { autoCapitalize: "none", keyboardType: "url" })}
        {input("location", "Nơi sống")}
        {input("birthDate", "Ngày sinh (yyyy-mm-dd)", { placeholder: "2004-05-20" })}
      </ScrollView>
    </>
  );
}

const s = StyleSheet.create({
  container: { padding: 16, gap: 12 },
  cover: { width: "100%", aspectRatio: 3, borderRadius: 12, backgroundColor: "#cbd5e1" },
  avatar: { width: 100, height: 100, borderRadius: 50, backgroundColor: "#e2e8f0" },
  hint: { textAlign: "center", color: "#0d9488", marginTop: 4 },
  field: { gap: 4 },
  label: { color: "#334155" },
  input: { borderWidth: 1, borderColor: "#cbd5e1", borderRadius: 10, padding: 10, backgroundColor: "#fff" },
  error: { color: "#dc2626", fontSize: 13 },
});