// src/pages/SettingsPage.tsx
import { useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { useNavigate } from "react-router-dom";
import {
  changePasswordSchema,
  getErrorMessage,
  type ChangePasswordFormData,
} from "@social/shared";

import { profile, auth } from "../api/client";
import { Navbar } from "../components/ui/Navbar";

import { BlockedList } from "../components/settings/BlockedList";
import { toast } from "../components/ui/toast";

const PASSWORD_FIELDS = [
  {
    name: "currentPassword",
    label: "Mật khẩu hiện tại",
    autoComplete: "current-password",
  },
  { name: "newPassword", label: "Mật khẩu mới", autoComplete: "new-password" },
  {
    name: "confirmPassword",
    label: "Nhập lại mật khẩu mới",
    autoComplete: "new-password",
  },
] as const;

export function SettingsPage() {
  const [activeTab, setActiveTab] = useState("");
  const navigate = useNavigate();

  const changePassword = profile.useChangePassword();
  const logout = auth.useLogout();

  const {
    register,
    handleSubmit,
    reset,
    setError,
    formState: { errors },
  } = useForm<ChangePasswordFormData>({
    resolver: zodResolver(changePasswordSchema),
    defaultValues: {
      currentPassword: "",
      newPassword: "",
      confirmPassword: "",
    },
  });

  const onSubmit = async (values: ChangePasswordFormData) => {
    try {
      await changePassword.mutateAsync(values);
      reset();
      toast.success("Đã đổi mật khẩu. Vui lòng đăng nhập lại.");

      // Backend đã thu hồi mọi refresh token → gọi logout để xóa cookie, rồi về login
      await logout.mutateAsync(undefined).catch(() => {});
      navigate("/login", { replace: true });
    } catch (err: unknown) {
      const e = err as { code?: string; message?: string };

      if (e?.code === "PASSWORD_001") {
        setError("currentPassword", { message: e.message });
      } else if (e?.code === "PASSWORD_004") {
        setError("newPassword", { message: e.message });
      } else if (e?.code === "PASSWORD_002") {
        setError("confirmPassword", { message: e.message });
      } else {
        toast.error(getErrorMessage(err));
      }
    }
  };

  return (
    <div className="min-h-screen bg-slate-100">
      <Navbar activeTab={activeTab} setActiveTab={setActiveTab} />

      <main className="mx-auto max-w-xl space-y-8 p-6">
        {/* ===== Đổi mật khẩu ===== */}
        <section className="rounded-xl bg-white p-6 shadow">
          <h2 className="mb-4 text-lg font-semibold">Đổi mật khẩu</h2>

          <form onSubmit={handleSubmit(onSubmit)} className="space-y-3">
            {PASSWORD_FIELDS.map((f) => (
              <label key={f.name} className="block">
                <span className="text-sm text-gray-700">{f.label}</span>
                <input
                  type="password"
                  autoComplete={f.autoComplete}
                  {...register(f.name)}
                  className="mt-1 w-full rounded-md border px-3 py-2 focus:outline-none focus:ring-2 focus:ring-teal-500"
                />
                {errors[f.name] && (
                  <span className="text-sm text-red-600">
                    {errors[f.name]?.message}
                  </span>
                )}
              </label>
            ))}

            <button
              type="submit"
              disabled={changePassword.isPending}
              className="rounded-md bg-teal-600 px-4 py-2 text-white hover:bg-teal-700 disabled:opacity-50"
            >
              {changePassword.isPending ? "Đang đổi…" : "Đổi mật khẩu"}
            </button>
          </form>
        </section>

        {/* ===== Quyền riêng tư ===== */}
        <section className="rounded-xl bg-white p-6 shadow">
          <h2 className="mb-2 text-lg font-semibold">Quyền riêng tư</h2>

          <label className="flex items-center justify-between gap-4 opacity-60">
            <span>
              <span className="block font-medium">Tài khoản riêng tư</span>
              <span className="block text-sm text-gray-500">
                Chỉ bạn bè mới xem được bài viết của bạn.
              </span>
            </span>
            <input type="checkbox" disabled className="h-5 w-5" />
          </label>

          <p className="mt-2 text-xs text-gray-400">
            Sắp có. Đang chờ API cài đặt phía backend.
          </p>
        </section>

        <BlockedList />
      </main>
    </div>
  );
}
