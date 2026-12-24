"use client";

import { useEffect, useState, type SubmitEvent } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import {
  ArrowLeft,
  ArrowRight,
  Eye,
  EyeOff,
  KeyRound,
  Lock,
  Mail,
  ShieldCheck,
} from "lucide-react";
import { FadeIn } from "@/components/ui/FadeIn";
import { AnimatedHeading } from "@/components/ui/AnimatedHeading";
import { ApiError } from "@/services/api-client";
import { login, restoreSession } from "@/services/auth";

// Temporary visual background — swap the URL when a final brand video is sourced.
const LOGIN_VIDEO_URL =
  "https://d8j0ntlcm91z4.cloudfront.net/user_38xzZboKViGWJOttwIXH07lWA1P/hf_20260403_050628_c4e32401-fab4-4a27-b7a8-6e9291cd5959.mp4";

/** Only paths inside the workspace are accepted, so a crafted link cannot send staff to another site. */
function nextPath(): string {
  const next = new URLSearchParams(window.location.search).get("next");
  return next === "/admin" || next?.startsWith("/admin/") ? next : "/admin";
}

export function LoginSection() {
  const [showPassword, setShowPassword] = useState(false);
  const [needsCode, setNeedsCode] = useState(false);
  const [error, setError] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);
  const router = useRouter();

  useEffect(() => {
    // Already signed in: skip the form. A failure just means there is no session.
    restoreSession().then(() => router.replace(nextPath()), () => {});
  }, [router]);

  async function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setError("");
    setIsSubmitting(true);
    try {
      const code = form.get("code");
      await login(String(form.get("email")), String(form.get("password")), code ? String(code) : undefined);
      router.replace(nextPath());
    } catch (cause) {
      if (cause instanceof ApiError && cause.code === "two_factor_required") {
        setNeedsCode(true);
      } else {
        setError(cause instanceof Error ? cause.message : "Đăng nhập thất bại.");
      }
      setIsSubmitting(false);
    }
  }

  return (
    <div className="grid min-h-screen w-full lg:grid-cols-2">
      <div className="relative hidden overflow-hidden bg-navy-900 lg:block">
        <video
          autoPlay
          muted
          loop
          playsInline
          className="absolute inset-0 h-full w-full object-cover"
        >
          <source src={LOGIN_VIDEO_URL} type="video/mp4" />
        </video>
        <div className="absolute inset-0 bg-linear-to-t from-navy-900 via-navy-900/20 to-transparent" />

        <div className="relative flex h-full flex-col justify-end p-12 text-white">
          <FadeIn duration={600}>
            <div className="liquid-glass mb-6 inline-flex w-fit items-center gap-2 rounded-pill px-4 py-2 text-sm">
              <ShieldCheck className="h-4 w-4 text-gold-600" />
              <span>Khu vực dành cho nhân sự công ty</span>
            </div>
          </FadeIn>

          <AnimatedHeading
            text={"Nắm bắt vấn đề,\nHành động tức thì"}
            className="text-5xl font-normal xl:text-6xl"
          />
        </div>
      </div>

      <div className="relative flex items-center justify-center bg-white px-6 py-16">
        <Link
          href="/"
          className="absolute left-6 top-6 inline-flex items-center gap-2 text-sm font-medium text-charcoal-600 transition-colors hover:text-charcoal-900"
        >
          <ArrowLeft className="h-4 w-4" />
          Về trang chủ
        </Link>

        <FadeIn duration={700} className="w-full max-w-md">
          <div className="mb-8 text-center">
            <h1 className="font-serif text-4xl text-charcoal-900">Chào mừng trở lại!</h1>
            <p className="mt-3 text-charcoal-600">
              <span className="font-semibold text-charcoal-900">Đăng nhập</span> vào không gian
              làm việc nội bộ.
            </p>
          </div>

          <form onSubmit={handleSubmit} className="space-y-4">
            <div className="relative">
              <Mail className="pointer-events-none absolute left-4 top-1/2 h-4 w-4 -translate-y-1/2 text-charcoal-600/50" />
              <input
                type="email"
                name="email"
                autoComplete="email"
                required
                aria-label="Địa chỉ email"
                placeholder="Vd. nguyenvana@gmail.com"
                className="w-full rounded-lg border border-neutral-300 bg-neutral-100 py-4 pl-11 pr-4 text-sm text-charcoal-900 outline-none transition-colors placeholder:text-charcoal-600/70 focus:border-navy-700 focus:bg-white"
              />
            </div>

            <div>
              <div className="relative">
                <Lock className="pointer-events-none absolute left-4 top-1/2 h-4 w-4 -translate-y-1/2 text-charcoal-600/50" />
                <input
                  type={showPassword ? "text" : "password"}
                  name="password"
                  autoComplete="current-password"
                  required
                  aria-label="Mật khẩu"
                  placeholder="Mật khẩu"
                  className="w-full rounded-lg border border-neutral-300 bg-neutral-100 py-4 pl-11 pr-11 text-sm text-charcoal-900 outline-none transition-colors placeholder:text-charcoal-600/70 focus:border-navy-700 focus:bg-white"
                />
                <button
                  type="button"
                  onClick={() => setShowPassword(!showPassword)}
                  aria-label={showPassword ? "Ẩn mật khẩu" : "Hiện mật khẩu"}
                  className="absolute right-4 top-1/2 -translate-y-1/2 text-charcoal-600/50 transition-colors hover:text-charcoal-900"
                >
                  {showPassword ? (
                    <EyeOff className="h-4 w-4" />
                  ) : (
                    <Eye className="h-4 w-4" />
                  )}
                </button>
              </div>

              <div className="mt-2 flex justify-end">
                <Link
                  href="/forgot-password"
                  className="text-xs font-medium text-charcoal-600 transition-colors hover:text-navy-900 hover:underline"
                >
                  Quên mật khẩu?
                </Link>
              </div>
            </div>

            {needsCode && (
              <div>
                <div className="relative">
                  <KeyRound className="pointer-events-none absolute left-4 top-1/2 h-4 w-4 -translate-y-1/2 text-charcoal-600/50" />
                  <input
                    name="code"
                    autoComplete="one-time-code"
                    required
                    autoFocus
                    maxLength={20}
                    aria-label="Mã xác thực 2 lớp"
                    placeholder="Mã xác thực 2 lớp"
                    className="w-full rounded-lg border border-neutral-300 bg-neutral-100 py-4 pl-11 pr-4 text-sm text-charcoal-900 outline-none transition-colors placeholder:text-charcoal-600/70 focus:border-navy-700 focus:bg-white"
                  />
                </div>
                <p className="mt-2 text-xs text-charcoal-600">
                  Nhập mã 6 số trong ứng dụng xác thực, hoặc một mã khôi phục nếu bạn mất điện thoại.
                </p>
              </div>
            )}

            {error && (
              <p role="alert" className="text-sm text-danger-600">
                {error}
              </p>
            )}

            <button
              type="submit"
              disabled={isSubmitting}
              className="flex w-full items-center justify-center gap-2 rounded-pill bg-navy-900 py-4 text-sm font-medium text-white transition-colors hover:bg-navy-700 disabled:opacity-50"
            >
              {isSubmitting ? "Đang đăng nhập..." : "Đăng nhập"}
              <ArrowRight className="h-4 w-4" />
            </button>
          </form>

          <p className="mt-6 text-center text-sm text-charcoal-600">
            Bạn là khách hàng?{" "}
            <Link
              href="/portal"
              className="font-semibold text-charcoal-900 underline underline-offset-4 hover:text-navy-900"
            >
              Vào cổng khách hàng
            </Link>
          </p>
        </FadeIn>
      </div>
    </div>
  );
}
