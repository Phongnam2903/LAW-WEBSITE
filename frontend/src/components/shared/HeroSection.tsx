"use client";

import { useState } from "react";
import Link from "next/link";
import { Menu, Sparkles, X } from "lucide-react";
import { FadeIn } from "@/components/ui/FadeIn";
import { AnimatedHeading } from "@/components/ui/AnimatedHeading";
import { NAV_LINKS } from "@/lib/site";

// Temporary visual background — swap the URL when a final brand video is sourced.
const HERO_VIDEO_URL =
  "https://d8j0ntlcm91z4.cloudfront.net/user_38xzZboKViGWJOttwIXH07lWA1P/hf_20260403_050628_c4e32401-fab4-4a27-b7a8-6e9291cd5959.mp4";

export function HeroSection() {
  const [menuOpen, setMenuOpen] = useState(false);

  return (
    <div className="relative h-screen w-full overflow-hidden bg-black">
      <video
        autoPlay
        muted
        loop
        playsInline
        className="absolute inset-0 h-full w-full object-cover"
      >
        <source src={HERO_VIDEO_URL} type="video/mp4" />
      </video>

      <div className="relative flex h-full flex-col text-white">
        <nav className="px-6 pt-6 md:px-12 lg:px-16">
          <div className="liquid-glass flex items-center justify-between rounded-xl px-4 py-2">
            <span className="whitespace-nowrap text-base font-semibold sm:text-2xl tracking-tight">Luật Nghiệp Hưng</span>

            <div className="hidden items-center gap-6 xl:flex">
              {NAV_LINKS.map((link) => (
                <Link
                  key={link.href}
                  href={link.href}
                  className="whitespace-nowrap text-sm transition-colors hover:text-gray-300"
                >
                  {link.label}
                </Link>
              ))}
            </div>

            <div className="flex items-center gap-2 sm:gap-3">
              <Link
                href="/chat"
                className="hidden items-center gap-1.5 rounded-lg border border-gold-600/40 bg-gold-600/10 px-3.5 py-2 text-xs font-semibold text-gold-600 transition-colors hover:bg-gold-600 hover:text-navy-900 md:inline-flex"
              >
                <Sparkles className="h-3.5 w-3.5" />
                Trợ lý AI
              </Link>
              <Link
                href="/login"
                className="hidden rounded-lg border border-white/30 px-5 py-2 text-sm font-medium text-white transition-colors hover:bg-white hover:text-black sm:inline-flex"
              >
                Nhân sự
              </Link>
              <Link
                href="/consultation"
                className="whitespace-nowrap rounded-lg bg-white px-3 py-2 text-xs sm:px-6 sm:text-sm font-medium text-black transition-colors hover:bg-gray-100"
              >
                Đặt lịch tư vấn
              </Link>
              <button
                type="button"
                onClick={() => setMenuOpen(!menuOpen)}
                aria-expanded={menuOpen}
                aria-label={menuOpen ? "Đóng menu" : "Mở menu"}
                className="rounded-lg p-2 hover:bg-white/10 xl:hidden"
              >
                {menuOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
              </button>
            </div>
          </div>
          {menuOpen && (
            <div className="mt-2 grid gap-1 rounded-xl bg-navy-900/95 p-4 xl:hidden">
              {[...NAV_LINKS, { label: "Trợ lý AI", href: "/chat" }].map((link) => (
                <Link key={link.href} href={link.href} className="rounded-lg px-3 py-2 text-sm hover:bg-white/10">
                  {link.label}
                </Link>
              ))}
            </div>
          )}
        </nav>

        <div className="flex flex-1 flex-col justify-end px-6 pb-12 md:px-12 lg:px-16 lg:pb-16">
          <div className="lg:grid lg:grid-cols-2 lg:items-end">
            <div>
              <AnimatedHeading
                text={"Bảo vệ quyền lợi.\nKiến tạo sự an tâm."}
                className="mb-4 text-4xl font-normal md:text-5xl lg:text-6xl xl:text-7xl"
              />

              <FadeIn delay={800} duration={1000}>
                <p className="mb-5 text-base text-gray-300 md:text-lg">
                  Đồng hành cùng cá nhân và doanh nghiệp bằng giải pháp pháp lý chuyên
                  nghiệp, minh bạch và hiệu quả.
                </p>
              </FadeIn>

              <FadeIn delay={1200} duration={1000}>
                <div className="flex flex-wrap gap-4">
                  <Link
                    href="/consultation"
                    className="rounded-lg bg-white px-8 py-3 font-medium text-black transition-colors hover:bg-gray-100"
                  >
                    Đặt lịch tư vấn
                  </Link>
                  <Link
                    href="/chat"
                    className="liquid-glass inline-flex items-center gap-2 rounded-lg border border-gold-600/40 px-6 py-3 font-medium text-gold-600 transition-colors hover:bg-gold-600 hover:text-navy-900"
                  >
                    <Sparkles className="h-4 w-4" />
                    Hỏi Trợ lý Pháp lý AI
                  </Link>
                </div>
              </FadeIn>
            </div>

            <div className="flex items-end justify-start lg:justify-end">
              <FadeIn delay={1400} duration={1000}>
                <div className="liquid-glass rounded-xl border border-white/20 px-6 py-3">
                  <p className="text-lg font-light md:text-xl lg:text-2xl">
                    Tư vấn. Tranh tụng. Đồng hành.
                  </p>
                </div>
              </FadeIn>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
