import { useState } from "react";
import { MailCheck, X } from "lucide-react";
import { getErrorMessage } from "@social/shared";

import { account, auth } from "../../api/client";
import { toast } from "../ui/toast";

/** Ô nhập mã 6 số + nút gửi lại mã. Dùng trong banner và trang Cài đặt. */
export function VerifyEmailForm({ email, onDone }: { email: string; onDone?: () => void }) {
  const [code, setCode] = useState("");
  const send = account.useSendVerification();
  const verify = account.useVerifyEmail();

  const submit = () => {
    if (code.length !== 6) return;
    verify.mutate(code, {
      onSuccess: () => {
        toast.success("Đã xác minh email");
        onDone?.();
      },
      onError: (e) => toast.error(getErrorMessage(e)),
    });
  };

  const resend = () =>
    send.mutate(undefined, {
      onSuccess: () => toast.success(`Đã gửi mã mới tới ${email}`),
      onError: (e) => toast.error(getErrorMessage(e)),
    });

  return (
    <div className="space-y-2">
      <p className="text-sm text-gray-700">
        Nhập mã 6 số đã gửi tới <b>{email}</b>. Mã có hiệu lực 15 phút.
      </p>
      <div className="flex flex-wrap items-center gap-2">
        <input
          value={code}
          onChange={(e) => setCode(e.target.value.replace(/\D/g, "").slice(0, 6))}
          onKeyDown={(e) => e.key === "Enter" && submit()}
          inputMode="numeric"
          autoComplete="one-time-code"
          placeholder="000000"
          aria-label="Mã xác minh"
          className="w-32 rounded-md border border-gray-300 bg-white px-3 py-2 text-center font-semibold tracking-[0.3em] text-gray-900 focus:outline-none focus:ring-2 focus:ring-teal-500"
        />
        <button type="button" onClick={submit} disabled={code.length !== 6 || verify.isPending}
          className="rounded-md bg-teal-600 px-4 py-2 text-sm font-semibold text-white hover:bg-teal-700 disabled:opacity-50">
          {verify.isPending ? "Đang xác minh..." : "Xác minh"}
        </button>
        <button type="button" onClick={resend} disabled={send.isPending}
          className="rounded-md px-3 py-2 text-sm font-semibold text-teal-700 hover:bg-teal-50 disabled:opacity-50">
          {send.isPending ? "Đang gửi..." : "Gửi lại mã"}
        </button>
      </div>
    </div>
  );
}

/** Thanh nhắc xác minh email, hiện trên mọi trang khi tài khoản chưa xác minh */
export function EmailVerificationBanner() {
  const { data: me } = auth.useMe();
  const [open, setOpen] = useState(false);
  const [hidden, setHidden] = useState(false);

  if (!me || me.emailVerified || !me.email || hidden) return null;

  return (
    <div className="border-b border-amber-200 bg-amber-50">
      <div className="mx-auto max-w-5xl px-4 py-2.5">
        <div className="flex items-center gap-3">
          <MailCheck className="h-5 w-5 shrink-0 text-amber-700" />
          <p className="flex-1 text-sm text-amber-900">
            Xác minh email để đăng bài, bình luận và nhắn tin.
          </p>
          <button type="button" onClick={() => setOpen((v) => !v)}
            className="rounded-md bg-amber-600 px-3 py-1.5 text-sm font-semibold text-white hover:bg-amber-700">
            {open ? "Đóng" : "Nhập mã"}
          </button>
          <button type="button" onClick={() => setHidden(true)} aria-label="Ẩn thông báo"
            className="rounded-full p-1 text-amber-700 hover:bg-amber-100">
            <X className="h-4 w-4" />
          </button>
        </div>
        {open && (
          <div className="mt-2 pl-8">
            <VerifyEmailForm email={me.email} onDone={() => setOpen(false)} />
          </div>
        )}
      </div>
    </div>
  );
}
