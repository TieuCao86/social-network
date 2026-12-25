import { useEffect, useState, type FormEvent } from "react";
import { Link, useNavigate } from "react-router-dom";
import { ArrowLeft, Eye, EyeOff, KeyRound, Lock, Mail } from "lucide-react";
import { getErrorMessage } from "@social/shared";

import { useAuth } from "../hooks/useAuth";
import { GradientButton } from "../components/ui/GradientButton";
import { toast } from "../components/ui/toast";
import logoImg_D from "../assets/logo_D.png";

const RESEND_SECONDS = 60;
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

const inputCls =
  "w-full pl-12 pr-4 py-3.5 rounded-2xl border border-slate-200 text-sm sm:text-base focus:outline-none focus:border-teal-500 focus:ring-4 focus:ring-teal-500/10 placeholder:text-slate-400 text-slate-800 transition bg-white";

/** Bước 1: nhập email → nhận mã 6 số qua mail. Bước 2: nhập mã + mật khẩu mới. */
export function ForgotPasswordPage() {
  const navigate = useNavigate();
  const { useForgotPassword, useResetPassword } = useAuth();
  const forgot = useForgotPassword();
  const reset = useResetPassword();

  const [step, setStep] = useState<"email" | "reset">("email");
  const [email, setEmail] = useState("");
  const [otp, setOtp] = useState("");
  const [password, setPassword] = useState("");
  const [confirm, setConfirm] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [cooldown, setCooldown] = useState(0);

  useEffect(() => {
    if (cooldown <= 0) return;
    const t = setTimeout(() => setCooldown((c) => c - 1), 1000);
    return () => clearTimeout(t);
  }, [cooldown]);

  const sendCode = async (e?: FormEvent) => {
    e?.preventDefault();
    setError(null);
    const value = email.trim().toLowerCase();
    if (!EMAIL_RE.test(value)) {
      setError("Email không hợp lệ.");
      return;
    }
    try {
      await forgot.mutateAsync(value);
      setEmail(value);
      setStep("reset");
      setCooldown(RESEND_SECONDS);
      toast.success("Nếu email có tài khoản, mã đã được gửi. Kiểm tra cả mục Spam.");
    } catch (err) {
      setError(getErrorMessage(err));
    }
  };

  const submitReset = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    if (!/^\d{6}$/.test(otp)) return setError("Mã gồm 6 chữ số.");
    if (password.length < 8) return setError("Mật khẩu mới phải từ 8 ký tự.");
    if (password !== confirm) return setError("Mật khẩu nhập lại không khớp.");
    try {
      await reset.mutateAsync({ email, otp, newPassword: password, confirmPassword: confirm });
      toast.success("Đã đặt lại mật khẩu. Đăng nhập bằng mật khẩu mới.");
      navigate("/login", { replace: true });
    } catch (err) {
      setError(getErrorMessage(err));
    }
  };

  return (
    <div className="min-h-screen w-full bg-[#ddf3f0] flex items-center justify-center p-6">
      <div className="w-full max-w-[484px] rounded-[38px] p-[3px] bg-gradient-to-r from-[#a7c8d5] to-[#cfefde] shadow-[0_30px_60px_-10px_rgba(0,0,0,0.35),0_10px_20px_-5px_rgba(0,0,0,0.2)]">
        <div className="w-full bg-white rounded-[36px] px-8 sm:px-12 py-10 flex flex-col">
          <div className="flex justify-center -mt-4 mb-6">
            <img src={logoImg_D} alt="ConnectHub" className="w-[240px] h-[120px] object-contain scale-150 select-none pointer-events-none" />
          </div>

          <h1 className="text-xl sm:text-2xl font-bold text-slate-800">
            {step === "email" ? "Quên mật khẩu" : "Đặt mật khẩu mới"}
          </h1>
          <p className="mt-1 mb-6 text-sm text-slate-500">
            {step === "email"
              ? "Nhập email đã đăng ký, chúng tôi sẽ gửi mã 6 số để đặt lại mật khẩu."
              : <>Nhập mã vừa gửi tới <span className="font-semibold text-slate-700">{email}</span>. Mã có hiệu lực 10 phút.</>}
          </p>

          {step === "email" ? (
            <form onSubmit={sendCode} className="space-y-5" noValidate>
              <div className="relative flex items-center">
                <Mail className="w-5 h-5 absolute left-4 text-slate-400 pointer-events-none" />
                <input
                  type="email"
                  autoComplete="email"
                  autoFocus
                  placeholder="Email"
                  aria-label="Email"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  className={inputCls}
                />
              </div>
              {error && <p className="text-sm text-rose-600" role="alert">{error}</p>}
              <GradientButton type="submit" isLoading={forgot.isPending}>
                {forgot.isPending ? "Đang gửi..." : "Gửi mã"}
              </GradientButton>
            </form>
          ) : (
            <form onSubmit={submitReset} className="space-y-4" noValidate>
              <div className="relative flex items-center">
                <KeyRound className="w-5 h-5 absolute left-4 text-slate-400 pointer-events-none" />
                <input
                  inputMode="numeric"
                  autoComplete="one-time-code"
                  autoFocus
                  maxLength={6}
                  placeholder="Mã 6 số"
                  aria-label="Mã 6 số"
                  value={otp}
                  onChange={(e) => setOtp(e.target.value.replace(/\D/g, "").slice(0, 6))}
                  className={`${inputCls} tracking-[0.4em] font-semibold`}
                />
              </div>
              <div className="relative flex items-center">
                <Lock className="w-5 h-5 absolute left-4 text-slate-400 pointer-events-none" />
                <input
                  type={showPassword ? "text" : "password"}
                  autoComplete="new-password"
                  placeholder="Mật khẩu mới (từ 8 ký tự)"
                  aria-label="Mật khẩu mới"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  className={`${inputCls} pr-12`}
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((s) => !s)}
                  aria-label={showPassword ? "Ẩn mật khẩu" : "Hiện mật khẩu"}
                  className="absolute right-4 text-slate-400 hover:text-slate-600"
                >
                  {showPassword ? <EyeOff className="w-5 h-5" /> : <Eye className="w-5 h-5" />}
                </button>
              </div>
              <div className="relative flex items-center">
                <Lock className="w-5 h-5 absolute left-4 text-slate-400 pointer-events-none" />
                <input
                  type={showPassword ? "text" : "password"}
                  autoComplete="new-password"
                  placeholder="Nhập lại mật khẩu mới"
                  aria-label="Nhập lại mật khẩu mới"
                  value={confirm}
                  onChange={(e) => setConfirm(e.target.value)}
                  className={inputCls}
                />
              </div>
              {error && <p className="text-sm text-rose-600" role="alert">{error}</p>}
              <div className="pt-1">
                <GradientButton type="submit" isLoading={reset.isPending}>
                  {reset.isPending ? "Đang lưu..." : "Đặt lại mật khẩu"}
                </GradientButton>
              </div>
              <div className="flex items-center justify-between text-sm">
                <button
                  type="button"
                  onClick={() => { setStep("email"); setError(null); setOtp(""); }}
                  className="text-slate-500 hover:text-slate-700"
                >
                  Đổi email
                </button>
                <button
                  type="button"
                  disabled={cooldown > 0 || forgot.isPending}
                  onClick={() => sendCode()}
                  className="font-semibold text-teal-700 hover:underline disabled:text-slate-400 disabled:no-underline"
                >
                  {cooldown > 0 ? `Gửi lại mã sau ${cooldown}s` : "Gửi lại mã"}
                </button>
              </div>
            </form>
          )}

          <Link to="/login" className="mt-8 inline-flex items-center justify-center gap-1.5 text-sm text-slate-500 hover:text-slate-700">
            <ArrowLeft className="w-4 h-4" /> Quay lại đăng nhập
          </Link>
        </div>
      </div>
    </div>
  );
}
