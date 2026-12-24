import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { Mail, Lock, Eye, EyeOff, User } from "lucide-react";
import {
  registerSchema,
  toRegisterRequest,
  getErrorMessage,
  type RegisterFormData,
} from "@social/shared";
import { useAuth } from "../hooks/useAuth";
import { GradientButton } from "../components/ui/GradientButton";

import logoImg_N from "../assets/logo_N.png";
import logoImg_D from "../assets/logo_D.png";
import communityImg from "../assets/community.png";
import { toast } from "../components/ui/toast";

const inputClass =
  "w-full pl-12 pr-4 py-3.5 rounded-2xl border border-slate-200 text-sm sm:text-base focus:outline-none focus:border-teal-500 focus:ring-4 focus:ring-teal-500/10 placeholder:text-slate-400 text-slate-800 transition bg-white";

export function RegisterPage() {
  const [showPassword, setShowPassword] = useState(false);
  const { useRegister, useLogin } = useAuth();
  const registerMutation = useRegister();
  const login = useLogin();
  const navigate = useNavigate();

  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<RegisterFormData>({
    resolver: zodResolver(registerSchema),
    defaultValues: {
      username: "",
      emailOrPhone: "",
      password: "",
      confirmPassword: "",
    },
  });

  const onSubmit = async (data: RegisterFormData) => {
    try {
      await registerMutation.mutateAsync(toRegisterRequest(data));
    } catch (err: any) {
      // Trùng username / email / phone → hiện ngay dưới ô tương ứng
      const fields = err?.data ?? {};
      if (err?.code === "USER_004" || fields.username) {
        setError("username", { message: fields.username ?? err.message });
      } else if (
        ["USER_003", "USER_006", "USER_007"].includes(err?.code) ||
        fields.email ||
        fields.phone
      ) {
        setError("emailOrPhone", {
          message: fields.email ?? fields.phone ?? err.message,
        });
      } else if (fields.password) {
        setError("password", { message: fields.password });
      } else {
        toast.error(getErrorMessage(err) || "Đăng ký thất bại");
      }
      return;
    }

    // Đăng ký xong → đăng nhập luôn
    try {
      await login.mutateAsync({
        phoneOrEmail: data.emailOrPhone.trim(),
        password: data.password,
      });
      navigate("/home", { replace: true });
    } catch {
      toast.success("Đã tạo tài khoản. Vui lòng đăng nhập.");
      navigate("/login", { replace: true });
    }
  };

  const busy = registerMutation.isPending || login.isPending;

  return (
    <div className="min-h-screen w-full flex flex-col lg:flex-row overflow-x-hidden">
      {/* NỬA TRÁI */}
      <div className="hidden lg:flex w-1/2 min-h-screen bg-[#e9f5f5] flex-col justify-between p-12 xl:p-16">
        <div className="w-full">
          <img
            src={logoImg_N}
            alt="ConnectHub"
            className="w-[380px] xl:w-[440px] h-auto object-contain select-none pointer-events-none drop-shadow-sm"
          />
        </div>
        <div className="flex items-center justify-center my-auto py-6">
          <img
            src={communityImg}
            alt="Community Illustration"
            className="w-full max-w-[620px] xl:max-w-[720px] h-auto object-contain select-none pointer-events-none drop-shadow-sm"
          />
        </div>
        <div className="h-14 xl:h-16" />
      </div>

      {/* NỬA PHẢI */}
      <div className="w-full lg:w-1/2 min-h-screen bg-[#ddf3f0] flex items-center justify-center p-6 sm:p-10 xl:p-12">
        <div className="w-full max-w-[484px] rounded-[38px] p-[3px] bg-gradient-to-r from-[#a7c8d5] to-[#cfefde] shadow-[0_30px_60px_-10px_rgba(0,0,0,0.35),0_10px_20px_-5px_rgba(0,0,0,0.2)]">
          <div className="w-full bg-white rounded-[36px] px-8 sm:px-12 py-10 sm:py-12 flex flex-col justify-center">
            <div className="flex justify-center -mt-4 sm:-mt-6 mb-6 overflow-visible">
              <img
                src={logoImg_D}
                alt="ConnectHub"
                className="w-[280px] sm:w-[320px] h-[140px] object-contain scale-[1.6] select-none pointer-events-none drop-shadow-sm"
              />
            </div>

            <h2 className="text-xl sm:text-2xl font-bold text-slate-800 mb-6 text-left">
              Sign Up
            </h2>

            <form
              onSubmit={handleSubmit(onSubmit)}
              className="space-y-4"
              noValidate
            >
              {/* Username */}
              <div>
                <div className="relative flex items-center">
                  <User className="w-5 h-5 absolute left-4 text-slate-400 pointer-events-none" />
                  <input
                    type="text"
                    placeholder="Username"
                    autoComplete="username"
                    {...register("username")}
                    className={inputClass}
                  />
                </div>
                {errors.username && (
                  <p className="text-xs text-rose-500 mt-1.5 ml-2">
                    {errors.username.message}
                  </p>
                )}
              </div>

              {/* Email / Phone */}
              <div>
                <div className="relative flex items-center">
                  <Mail className="w-5 h-5 absolute left-4 text-slate-400 pointer-events-none" />
                  <input
                    type="text"
                    placeholder="Email / Phone"
                    autoComplete="email"
                    {...register("emailOrPhone")}
                    className={inputClass}
                  />
                </div>
                {errors.emailOrPhone && (
                  <p className="text-xs text-rose-500 mt-1.5 ml-2">
                    {errors.emailOrPhone.message}
                  </p>
                )}
              </div>

              {/* Password */}
              <div>
                <div className="relative flex items-center">
                  <Lock className="w-5 h-5 absolute left-4 text-slate-400 pointer-events-none" />
                  <input
                    type={showPassword ? "text" : "password"}
                    placeholder="Password"
                    autoComplete="new-password"
                    {...register("password")}
                    className={`${inputClass} pr-12`}
                  />
                  <button
                    type="button"
                    onClick={() => setShowPassword(!showPassword)}
                    className="absolute right-4 text-slate-400 hover:text-slate-600 focus:outline-none"
                  >
                    {showPassword ? (
                      <EyeOff className="w-5 h-5" />
                    ) : (
                      <Eye className="w-5 h-5" />
                    )}
                  </button>
                </div>
                {errors.password && (
                  <p className="text-xs text-rose-500 mt-1.5 ml-2">
                    {errors.password.message}
                  </p>
                )}
              </div>

              {/* Confirm password */}
              <div>
                <div className="relative flex items-center">
                  <Lock className="w-5 h-5 absolute left-4 text-slate-400 pointer-events-none" />
                  <input
                    type={showPassword ? "text" : "password"}
                    placeholder="Confirm password"
                    autoComplete="new-password"
                    {...register("confirmPassword")}
                    className={inputClass}
                  />
                </div>
                {errors.confirmPassword && (
                  <p className="text-xs text-rose-500 mt-1.5 ml-2">
                    {errors.confirmPassword.message}
                  </p>
                )}
              </div>

              <div className="pt-2">
                <GradientButton type="submit" isLoading={busy}>
                  {busy ? "Creating account..." : "SIGN UP"}
                </GradientButton>
              </div>
            </form>

            <p className="text-center text-xs sm:text-sm text-slate-500 mt-6">
              Already have an account?{" "}
              <Link
                to="/login"
                className="text-[#0284C7] font-semibold hover:underline"
              >
                Sign In
              </Link>
            </p>
          </div>
        </div>
      </div>
    </div>
  );
}
