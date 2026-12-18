import { z } from "zod";

export const loginSchema = z.object({
  phoneOrEmail: z
    .string({ message: "Vui lòng nhập email hoặc số điện thoại" })
    .min(1, "Vui lòng nhập email hoặc số điện thoại"),

  password: z
    .string({ message: "Vui lòng nhập mật khẩu" })
    .min(1, "Vui lòng nhập mật khẩu"),
});

export const registerSchema = z
  .object({
    username: z.string().trim().min(3, "Tên người dùng từ 3–50 ký tự").max(50, "Tên người dùng từ 3–50 ký tự"),
    emailOrPhone: z.string().trim().min(1, "Nhập email hoặc số điện thoại"),
    password: z.string().min(8, "Mật khẩu ít nhất 8 ký tự").max(72, "Mật khẩu tối đa 72 ký tự"),
    confirmPassword: z.string(),
  })
  .refine((d) => d.password === d.confirmPassword, { path: ["confirmPassword"], message: "Mật khẩu xác nhận không khớp" });

export type RegisterFormData = z.infer<typeof registerSchema>;

/** Form có 1 ô → tách ra email hoặc phone */
export const toRegisterRequest = (d: RegisterFormData) => {
  const v = d.emailOrPhone.trim();
  return v.includes("@")
    ? { username: d.username.trim(), email: v.toLowerCase(), password: d.password }
    : { username: d.username.trim(), phone: v, password: d.password };
};

export const profileSchema = z.object({
  fullName: z.string().trim().max(100, "Tối đa 100 ký tự").optional().or(z.literal("")),
  bio: z.string().max(300, "Tối đa 300 ký tự").optional().or(z.literal("")),
  website: z.string().trim().url("Website không hợp lệ").optional().or(z.literal("")),
  location: z.string().trim().max(100).optional().or(z.literal("")),
  birthDate: z.string().optional().or(z.literal("")),       // "yyyy-MM-dd"
});
export type ProfileFormData = z.infer<typeof profileSchema>;

/** "" → null để backend lưu null thay vì chuỗi rỗng */
export const toUpdateProfileRequest = (d: ProfileFormData) =>
  Object.fromEntries(Object.entries(d).map(([k, v]) => [k, v === "" ? null : v]));

export const changePasswordSchema = z
  .object({
    currentPassword: z.string().min(1, "Nhập mật khẩu hiện tại"),
    newPassword: z.string().min(8, "Mật khẩu mới ít nhất 8 ký tự").max(72, "Tối đa 72 ký tự"),
    confirmPassword: z.string(),
  })
  .refine((d) => d.newPassword === d.confirmPassword, { path: ["confirmPassword"], message: "Mật khẩu xác nhận không khớp" })
  .refine((d) => d.newPassword !== d.currentPassword, { path: ["newPassword"], message: "Mật khẩu mới phải khác mật khẩu cũ" });
export type ChangePasswordFormData = z.infer<typeof changePasswordSchema>;

export type LoginFormData = z.infer<typeof loginSchema>;