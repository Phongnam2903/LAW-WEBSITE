"use client";

import { useState } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { Menu, Search, Sparkles, UserRound, X } from "lucide-react";
import { cn } from "@/lib/cn";
import { NAV_LINKS, SITE } from "@/lib/site";

export function SiteHeader() {
  const pathname = usePathname();
  const [open, setOpen] = useState(false);

  return (
    <header className="sticky top-0 z-30 border-b border-neutral-300 bg-white">
      <div className="mx-auto flex max-w-7xl items-center justify-between gap-4 px-6 py-4">
        <Link href="/" className="whitespace-nowrap font-serif text-xl font-bold tracking-tight text-navy-900">
          {SITE.name}
        </Link>

        <nav aria-label="Điều hướng chính" className="hidden items-center gap-6 xl:flex">
          {NAV_LINKS.map((link) => (
            <Link
              key={link.href}
              href={link.href}
              aria-current={pathname.startsWith(link.href) ? "page" : undefined}
              className={cn(
                "whitespace-nowrap text-sm transition-colors hover:text-navy-900",
                pathname.startsWith(link.href) ? "font-semibold text-navy-900" : "text-charcoal-600"
              )}
            >
              {link.label}
            </Link>
          ))}
        </nav>

        <div className="flex items-center gap-2">
          {[
            { href: "/search", label: "Tìm kiếm", icon: Search },
            { href: "/portal", label: "Cổng khách hàng", icon: UserRound },
          ].map(({ href, label, icon: Icon }) => (
            <Link key={href} href={href} aria-label={label} title={label} className="hidden rounded-lg p-2 text-navy-900 hover:bg-neutral-100 sm:block">
              <Icon className="h-5 w-5" />
            </Link>
          ))}
          <Link
            href="/chat"
            className="hidden items-center gap-1.5 rounded-lg border border-neutral-300 px-3 py-2 whitespace-nowrap text-sm font-medium text-navy-900 transition-colors hover:bg-neutral-100 sm:inline-flex"
          >
            <Sparkles className="h-4 w-4 text-gold-600" />
            Trợ lý AI
          </Link>
          <Link
            href="/consultation"
            className="whitespace-nowrap rounded-lg bg-navy-900 px-4 py-2 text-sm font-medium text-white transition-colors hover:bg-navy-700"
          >
            Đặt lịch
          </Link>
          <button
            type="button"
            onClick={() => setOpen(!open)}
            aria-expanded={open}
            aria-controls="mobile-nav"
            aria-label={open ? "Đóng menu" : "Mở menu"}
            className="rounded-lg p-2 text-navy-900 hover:bg-neutral-100 xl:hidden"
          >
            {open ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
          </button>
        </div>
      </div>

      {open && (
        <nav id="mobile-nav" aria-label="Điều hướng di động" className="border-t border-neutral-300 px-6 py-3 xl:hidden">
          {[...NAV_LINKS, { label: "Trợ lý AI", href: "/chat" }, { label: "Cổng khách hàng", href: "/portal" }, { label: "Tìm kiếm", href: "/search" }].map((link) => (
            <Link
              key={link.href}
              href={link.href}
              onClick={() => setOpen(false)}
              className="block py-2.5 text-sm text-charcoal-900"
            >
              {link.label}
            </Link>
          ))}
        </nav>
      )}
    </header>
  );
}
