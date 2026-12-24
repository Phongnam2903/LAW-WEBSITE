"use client";

import { useEffect, useState, type ReactNode } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import {
  BarChart3, BookOpen, Briefcase, CalendarDays, FileText, Inbox, LayoutDashboard, ListChecks, LogOut, Menu,
  MessageSquareWarning, Newspaper, Receipt, ScrollText, UserRound, Users,
} from "lucide-react";
import { ROLE_LABELS } from "@/components/admin/labels";
import { NotificationBell } from "@/components/admin/NotificationBell";
import { SessionContext } from "@/components/admin/session";
import { Button } from "@/components/admin/ui";
import { cn } from "@/lib/cn";
import { SITE } from "@/lib/site";
import { ApiError } from "@/services/api-client";
import { logout, restoreSession } from "@/services/auth";
import type { AuthUser, Role } from "@/types/admin";

const CASEWORK: Role[] = ["SUPER_ADMIN", "LEGAL_ASSISTANT", "LAWYER"];
const OFFICE: Role[] = ["SUPER_ADMIN", "LEGAL_ASSISTANT"];
const CONTENT: Role[] = ["SUPER_ADMIN", "CONTENT_CREATOR"];

/** Hides what a role cannot use. The API enforces the permissions. */
const NAV: { href: string; label: string; icon: typeof Inbox; roles: Role[] }[] = [
  { href: "/admin", label: "Tổng quan", icon: LayoutDashboard, roles: [...CASEWORK, "CONTENT_CREATOR"] },
  { href: "/admin/leads", label: "Yêu cầu tư vấn", icon: Inbox, roles: CASEWORK },
  { href: "/admin/appointments", label: "Lịch hẹn", icon: CalendarDays, roles: CASEWORK },
  { href: "/admin/cases", label: "Hồ sơ vụ việc", icon: Briefcase, roles: CASEWORK },
  { href: "/admin/tasks", label: "Thời hạn, việc cần làm", icon: ListChecks, roles: CASEWORK },
  { href: "/admin/invoices", label: "Phí dịch vụ", icon: Receipt, roles: CASEWORK },
  { href: "/admin/reports", label: "Báo cáo", icon: BarChart3, roles: OFFICE },
  { href: "/admin/feedback", label: "Góp ý trợ lý AI", icon: MessageSquareWarning, roles: CASEWORK },
  { href: "/admin/content/services", label: "Dịch vụ", icon: BookOpen, roles: CONTENT },
  { href: "/admin/content/blogs", label: "Bài viết", icon: Newspaper, roles: CONTENT },
  { href: "/admin/content/case-studies", label: "Vụ việc tiêu biểu", icon: FileText, roles: [...CONTENT, "LAWYER"] },
  { href: "/admin/lawyers", label: "Hồ sơ luật sư", icon: UserRound, roles: CONTENT },
  { href: "/admin/users", label: "Người dùng", icon: Users, roles: ["SUPER_ADMIN"] },
  { href: "/admin/audit-logs", label: "Nhật ký hệ thống", icon: ScrollText, roles: ["SUPER_ADMIN"] },
];

export function AdminShell({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  const [user, setUser] = useState<AuthUser | null>(null);
  const [error, setError] = useState("");
  const [attempt, setAttempt] = useState(0);
  const [menuOpen, setMenuOpen] = useState(false);

  useEffect(() => {
    restoreSession().then(setUser, (cause) => {
      if (cause instanceof ApiError && cause.status === 401) {
        window.location.replace(`/login?next=${encodeURIComponent(window.location.pathname)}`);
      } else {
        setError(cause instanceof Error ? cause.message : "Không kết nối được máy chủ.");
      }
    });
  }, [attempt]);

  async function signOut() {
    // Even if the server cannot be reached, the page load drops the token held in memory.
    await logout().catch(() => {});
    window.location.replace("/login");
  }

  if (!user) {
    return (
      <div className="flex min-h-screen flex-col items-center justify-center gap-4 bg-neutral-100 text-sm text-charcoal-600">
        {error || "Đang kiểm tra phiên đăng nhập..."}
        {error && (
          <Button
            onClick={() => {
              setError("");
              setAttempt(attempt + 1);
            }}
          >
            Thử lại
          </Button>
        )}
      </div>
    );
  }

  const items = NAV.filter((item) => item.roles.includes(user.roleId));
  const isActive = (href: string) => (href === "/admin" ? pathname === href : pathname.startsWith(href));

  return (
    <SessionContext value={user}>
      <div className="flex min-h-screen bg-neutral-100 text-charcoal-900">
        <aside
          className={cn(
            "fixed inset-y-0 left-0 z-30 w-60 flex-col bg-navy-900 text-neutral-300 lg:sticky lg:top-0 lg:flex lg:h-screen",
            menuOpen ? "flex" : "hidden"
          )}
        >
          <Link href="/" className="px-5 py-5 font-serif text-lg font-bold text-white">
            {SITE.name}
          </Link>
          <nav aria-label="Quản trị" className="flex-1 space-y-1 overflow-y-auto px-3">
            {items.map(({ href, label, icon: Icon }) => (
              <Link
                key={href}
                href={href}
                onClick={() => setMenuOpen(false)}
                aria-current={isActive(href) ? "page" : undefined}
                className={cn(
                  "flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm hover:bg-white/10",
                  isActive(href) && "bg-white/10 font-medium text-white"
                )}
              >
                <Icon className="h-4 w-4" />
                {label}
              </Link>
            ))}
          </nav>
        </aside>
        {menuOpen && (
          <button
            type="button"
            aria-label="Đóng menu"
            onClick={() => setMenuOpen(false)}
            className="fixed inset-0 z-20 bg-black/40 lg:hidden"
          />
        )}

        <div className="flex min-w-0 flex-1 flex-col">
          <header className="sticky top-0 z-10 flex items-center justify-between border-b border-neutral-300 bg-white px-4 py-3">
            <button
              type="button"
              aria-label="Mở menu"
              onClick={() => setMenuOpen(true)}
              className="rounded-lg p-2 hover:bg-neutral-100 lg:invisible"
            >
              <Menu className="h-5 w-5" />
            </button>
            <div className="flex items-center gap-3">
              <NotificationBell />
              <Link href="/admin/account" className="text-right text-sm hover:underline">
                <span className="block font-medium text-navy-900">{user.fullName}</span>
                <span className="block text-xs text-charcoal-600">{ROLE_LABELS[user.roleId]}</span>
              </Link>
              <button type="button" onClick={signOut} aria-label="Đăng xuất" className="rounded-lg p-2 hover:bg-neutral-100">
                <LogOut className="h-5 w-5" />
              </button>
            </div>
          </header>
          <main className="flex-1 p-4 sm:p-6">{children}</main>
        </div>
      </div>
    </SessionContext>
  );
}
