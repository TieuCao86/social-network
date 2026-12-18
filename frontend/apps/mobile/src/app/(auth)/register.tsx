import { useForm, Controller } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { Link } from "expo-router";
import { Alert, KeyboardAvoidingView, Platform, StyleSheet, Text, TextInput, View } from "react-native";
import { registerSchema, toRegisterRequest, getErrorMessage, type RegisterFormData } from "@social/shared";
import { useAuth } from "../../hooks/useAuth";
import { session } from "../../auth/session";
import { GradientButton } from "../../components/ui/GradientButton";

const FIELDS: { name: keyof RegisterFormData; label: string; secure?: boolean; keyboard?: "email-address" }[] = [
  { name: "username", label: "Tên người dùng" },
  { name: "emailOrPhone", label: "Email hoặc số điện thoại", keyboard: "email-address" },
  { name: "password", label: "Mật khẩu", secure: true },
  { name: "confirmPassword", label: "Nhập lại mật khẩu", secure: true },
];

export default function RegisterScreen() {
  const { useRegister, useLogin } = useAuth();
  const registerMut = useRegister();
  const login = useLogin();

  const { control, handleSubmit, formState: { errors } } = useForm<RegisterFormData>({
    resolver: zodResolver(registerSchema),
    defaultValues: { username: "", emailOrPhone: "", password: "", confirmPassword: "" },
  });

  const onSubmit = async (data: RegisterFormData) => {
    try {
      await registerMut.mutateAsync(toRegisterRequest(data));
      // Đăng ký xong → đăng nhập luôn
      const res = await login.mutateAsync({ phoneOrEmail: data.emailOrPhone.trim(), password: data.password });
      await session.signIn(res.accessToken!, res.refreshToken!);   // (auth)/_layout tự Redirect vào /feed
    } catch (err) {
      Alert.alert("Đăng ký thất bại", getErrorMessage(err));
    }
  };

  return (
    <KeyboardAvoidingView behavior={Platform.OS === "ios" ? "padding" : undefined} style={s.container}>
      <Text style={s.title}>Tạo tài khoản</Text>

      {FIELDS.map((f) => (
        <View key={f.name} style={s.field}>
          <Text style={s.label}>{f.label}</Text>
          <Controller control={control} name={f.name} render={({ field }) => (
            <TextInput style={s.input} value={field.value} onChangeText={field.onChange} onBlur={field.onBlur}
              secureTextEntry={f.secure} autoCapitalize="none" keyboardType={f.keyboard} />
          )} />
          {errors[f.name] && <Text style={s.error}>{errors[f.name]?.message}</Text>}
        </View>
      ))}

      <GradientButton isLoading={registerMut.isPending || login.isPending} onPress={handleSubmit(onSubmit)}>
        Đăng ký
      </GradientButton>

      <Link href="/login" style={s.link}>Đã có tài khoản? Đăng nhập</Link>
    </KeyboardAvoidingView>
  );
}

const s = StyleSheet.create({
  container: { flex: 1, justifyContent: "center", padding: 24, gap: 12, backgroundColor: "#F8FAFC" },
  title: { fontSize: 26, fontWeight: "800", color: "#0f766e", marginBottom: 8 },
  field: { gap: 4 },
  label: { fontSize: 14, color: "#334155" },
  input: { borderWidth: 1, borderColor: "#cbd5e1", borderRadius: 10, paddingHorizontal: 12, paddingVertical: 10, backgroundColor: "#fff" },
  error: { color: "#dc2626", fontSize: 13 },
  link: { textAlign: "center", color: "#0d9488", marginTop: 8 },
});