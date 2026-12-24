import Link from "next/link";
import { Clock, Mail, MapPin, Phone } from "lucide-react";
import { NAV_LINKS, SITE, telHref } from "@/lib/site";

export function SiteFooter() {
  return (
    <footer className="bg-navy-900 text-neutral-300">
      <div className="mx-auto grid max-w-7xl gap-10 px-6 py-12 text-sm md:grid-cols-3">
        <div>
          <p className="font-serif text-xl font-bold text-white">{SITE.name}</p>
          <p className="mt-3 leading-relaxed">{SITE.legalName}</p>
        </div>
        <nav aria-label="Liên kết cuối trang" className="grid grid-cols-2 content-start gap-2">
          {NAV_LINKS.map((link) => (
            <Link key={link.href} href={link.href} className="hover:text-white">
              {link.label}
            </Link>
          ))}
          <Link href="/portal" className="hover:text-white">
            Cổng khách hàng
          </Link>
          <Link href="/privacy" className="hover:text-white">
            Chính sách bảo mật
          </Link>
          <Link href="/login" className="hover:text-white">
            Dành cho nhân sự
          </Link>
        </nav>
        <address className="space-y-3 not-italic">
          <p className="flex gap-2">
            <MapPin className="mt-0.5 h-4 w-4 shrink-0 text-gold-600" />
            {SITE.address}
          </p>
          <p className="flex gap-2">
            <Phone className="mt-0.5 h-4 w-4 shrink-0 text-gold-600" />
            <a href={telHref(SITE.hotline)} className="hover:text-white">
              {SITE.hotline}
            </a>
          </p>
          {SITE.email && (
            <p className="flex gap-2">
              <Mail className="mt-0.5 h-4 w-4 shrink-0 text-gold-600" />
              <a href={`mailto:${SITE.email}`} className="hover:text-white">
                {SITE.email}
              </a>
            </p>
          )}
          <p className="flex gap-2">
            <Clock className="mt-0.5 h-4 w-4 shrink-0 text-gold-600" />
            {SITE.hours}
          </p>
        </address>
      </div>
      <p className="border-t border-white/10 px-6 py-4 text-center text-xs">
        Nội dung trên website chỉ mang tính tham khảo, không thay thế ý kiến tư vấn pháp lý chính thức.
      </p>
    </footer>
  );
}
