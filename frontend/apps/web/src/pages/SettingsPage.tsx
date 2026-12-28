// src/pages/SettingsPage.tsx
import { useState, type ReactNode } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { useNavigate } from "react-router-dom";
import { CheckCircle2 } from "lucide-react";
import {
  changePasswordSchema,
  getErrorMessage,
  type ChangePasswordFormData,
  type MessagePrivacy,
  type UserSettings,
} from "@social/shared";

import { account, auth, profile } from "../api/client";
import { Navbar } from "../components/ui/Navbar";
import { BlockedList } from "../components/settings/BlockedList";
import { VerifyEmailForm } from "../components/account/EmailVerification";
import { toast } from "../components/ui/toast";

const PASSWORD_FIELDS = [
  { name: "currentPassword", label: "Mật khẩu hiện tại", autoComplete: "current-password" },
  { name: "newPassword", label: "Mật khẩu mới", autoComplete: "new-password" },
  { name: "confirmPassword", label: "Nhập lại mật khẩu mới", autoComplete: "new-password" },
] as const;

const MESSAGE_OPTIONS: { value: MessagePrivacy; label: string; hint: string }[] = [
  { value: "EVERYONE", label: "Mọi người", hint: "Ai cũng có thể bắt đầu cuộc trò chuyện với bạn." },
  { value: "FRIENDS", label: "Bạn bè", hint: "Chỉ bạn bè mới nhắn tin mới được cho bạn." },
  { value: "NOBODY", label: "Không ai", hint: "Không ai bắt đầu được cuộc trò chuyện mới. Cuộc trò chuyện cũ vẫn giữ." },
];

type NotifyKey = "notifyReactions" | "notifyComments" | "notifyFriendRequests" | "notifyFollowers" | "notifyMentions" | "notifyShares";

const NOTIFY_OPTIONS: { key: NotifyKey; label: string }[] = [
  { key: "notifyReactions", label: "Khi có người bày tỏ cảm xúc với bài viết của bạn" },
  { key: "notifyComments", label: "Khi có người bình luận hoặc trả lời bình luận" },
  { key: "notifyMentions", label: "Khi có người gắn thẻ bạn" },
  { key: "notifyShares", label: "Khi có người chia sẻ bài viết của bạn" },
  { key: "notifyFriendRequests", label: "Lời mời kết bạn và chấp nhận kết bạn" },
  { key: "notifyFollowers", label: "Khi có người theo dõi bạn" },
];

function Section({ title, description, children }: { title: string; description?: string; children: ReactNode }) {
  return (
    <section className="rounded-xl bg-white p-6 shadow">
      <h2 className="text-lg font-semibold text-gray-900">{title}</h2>
      {description && <p className="mt-0.5 text-sm text-gray-500">{description}</p>}
      <div className="mt-4">{children}</div>
    </section>
  );
}

function Toggle({ label, hint, checked, onChange, disabled }: {
  label: string; hint?: string; checked: boolean; onChange: (v: boolean) => void; disabled?: boolean;
}) {
  return (
    <label className={`flex items-center justify-between gap-4 py-2.5 ${disabled ? "opacity-60" : "cursor-pointer"}`}>
      <span className="min-w-0">
        <span className="block text-[15px] text-gray-900">{label}</span>
        {hint && <span className="block text-sm text-gray-500">{hint}</span>}
      </span>
      <span className="relative inline-flex shrink-0">
        <input type="checkbox" role="switch" className="peer sr-only" checked={checked} disabled={disabled}
          onChange={(e) => onChange(e.target.checked)} />
        <span className="h-6 w-11 rounded-full bg-gray-300 transition peer-checked:bg-teal-600 peer-focus-visible:ring-2 peer-focus-visible:ring-teal-500 peer-focus-visible:ring-offset-2" />
        <span className="pointer-events-none absolute left-0.5 top-0.5 h-5 w-5 rounded-full bg-white shadow transition peer-checked:translate-x-5" />
      </span>
    </label>
  );
}

function EmailStatus() {
  const { data: me } = auth.useMe();
  if (!me) return null;
  if (!me.email) {
    return <p className="text-sm text-gray-600">Tài khoản đăng ký bằng số điện thoại, không cần xác minh email.</p>;
  }
  if (me.emailVerified) {
    return (
      <p className="flex items-center gap-2 text-sm text-gray-700">
        <CheckCircle2 className="h-4 w-4 text-teal-600" /> {me.email} đã được xác minh.
      </p>
    );
  }
  return (
    <div className="space-y-2 rounded-lg bg-amber-50 p-3">
      <p className="text-sm font-semibold text-amber-900">Email chưa xác minh</p>
      <VerifyEmailForm email={me.email} />
    </div>
  );
}

function ChangePasswordForm() {
  const navigate = useNavigate();
  const changePassword = profile.useChangePassword();
  const logout = auth.useLogout();
  const { register, handleSubmit, reset, setError, formState: { errors } } = useForm<ChangePasswordFormData>({
    resolver: zodResolver(changePasswordSchema),
    defaultValues: { currentPassword: "", newPassword: "", confirmPassword: "" },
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
      if (e?.code === "PASSWORD_001") setError("currentPassword", { message: e.message });
      else if (e?.code === "PASSWORD_004") setError("newPassword", { message: e.message });
      else if (e?.code === "PASSWORD_002") setError("confirmPassword", { message: e.message });
      else toast.error(getErrorMessage(err));
    }
  };

  return (
    <form onSubmit={handleSubmit(onSubmit)} className="space-y-3">
      {PASSWORD_FIELDS.map((f) => (
        <label key={f.name} className="block">
          <span className="text-sm text-gray-700">{f.label}</span>
          <input type="password" autoComplete={f.autoComplete} {...register(f.name)}
            className="mt-1 w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-gray-900 focus:outline-none focus:ring-2 focus:ring-teal-500" />
          {errors[f.name] && <span className="text-sm text-red-600">{errors[f.name]?.message}</span>}
        </label>
      ))}
      <button type="submit" disabled={changePassword.isPending}
        className="rounded-md bg-teal-600 px-4 py-2 font-semibold text-white hover:bg-teal-700 disabled:opacity-50">
        {changePassword.isPending ? "Đang đổi…" : "Đổi mật khẩu"}
      </button>
    </form>
  );
}

export function SettingsPage() {
  const [activeTab, setActiveTab] = useState("");
  const settings = account.useSettings();
  const update = account.useUpdateSettings();
  const s = settings.data;

  const save = (body: Partial<UserSettings>) =>
    update.mutate(body, { onError: (e) => toast.error(getErrorMessage(e)) });

  return (
    <div className="min-h-screen bg-slate-100">
      <Navbar activeTab={activeTab} setActiveTab={setActiveTab} />

      <main className="mx-auto max-w-xl space-y-6 p-6">
        <h1 className="text-2xl font-bold text-gray-900">Cài đặt</h1>

        <Section title="Email">
          <EmailStatus />
        </Section>

        <Section title="Đổi mật khẩu" description="Đổi xong bạn sẽ bị đăng xuất khỏi mọi thiết bị.">
          <ChangePasswordForm />
        </Section>

        <Section title="Quyền riêng tư">
          {settings.isLoading && <p className="text-sm text-gray-500">Đang tải...</p>}
          {settings.isError && <p className="text-sm text-red-600">Không tải được cài đặt. Hãy tải lại trang.</p>}
          {s && (
            <>
              <fieldset>
                <legend className="text-[15px] font-medium text-gray-900">Ai được nhắn tin cho bạn</legend>
                <div className="mt-2 space-y-1">
                  {MESSAGE_OPTIONS.map((o) => (
                    <label key={o.value} className="flex cursor-pointer items-start gap-3 rounded-lg p-2 hover:bg-gray-50">
                      <input type="radio" name="messagePrivacy" value={o.value} checked={s.messagePrivacy === o.value}
                        onChange={() => save({ messagePrivacy: o.value })} className="mt-1 h-4 w-4 accent-teal-600" />
                      <span>
                        <span className="block text-[15px] text-gray-900">{o.label}</span>
                        <span className="block text-sm text-gray-500">{o.hint}</span>
                      </span>
                    </label>
                  ))}
                </div>
              </fieldset>
              <div className="mt-3 divide-y divide-gray-100 border-t border-gray-100">
                <Toggle label="Cho phép người khác tìm thấy bạn" hint="Tắt thì bạn không xuất hiện trong kết quả tìm kiếm."
                  checked={s.searchable} onChange={(v) => save({ searchable: v })} />
                <Toggle label="Cho phép gắn thẻ bạn" hint="Tắt thì bạn không nhận thông báo khi bị @gắn thẻ."
                  checked={s.allowTagging} onChange={(v) => save({ allowTagging: v })} />
              </div>
            </>
          )}
        </Section>

        <Section title="Thông báo" description="Chọn những gì bạn muốn được báo.">
          {s && (
            <div className="divide-y divide-gray-100">
              {NOTIFY_OPTIONS.map((o) => (
                <Toggle key={o.key} label={o.label} checked={s[o.key]} onChange={(v) => save({ [o.key]: v })} />
              ))}
            </div>
          )}
        </Section>

        <BlockedList />
      </main>
    </div>
  );
}
