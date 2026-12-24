/**
 * Company details shown across the site. The defaults are placeholders carried over from the first
 * mock-ups: set the NEXT_PUBLIC_* variables (see .env.example) before going live.
 */
export const SITE = {
  name: "Luật Nghiệp Hưng",
  legalName: "Công ty Luật Hợp danh Nghiệp Hưng",
  url: process.env.NEXT_PUBLIC_SITE_URL || "http://localhost:3000",
  hotline: process.env.NEXT_PUBLIC_CONTACT_HOTLINE || "1900 1234",
  phone: process.env.NEXT_PUBLIC_CONTACT_PHONE || "(028) 3822 9999",
  email: process.env.NEXT_PUBLIC_CONTACT_EMAIL || "",
  address:
    process.env.NEXT_PUBLIC_CONTACT_ADDRESS ||
    "Tầng 18, Tòa nhà Nghiệp Hưng, Phường Bến Nghé, Quận 1, TP. Hồ Chí Minh",
  hours: process.env.NEXT_PUBLIC_CONTACT_HOURS || "Thứ Hai - Thứ Bảy: 08:00 - 17:30",
  /** Each channel stays hidden until its address is configured. */
  zaloUrl: process.env.NEXT_PUBLIC_ZALO_URL || "",
  messengerUrl: process.env.NEXT_PUBLIC_MESSENGER_URL || "",
} as const;

export function telHref(phone: string): string {
  return `tel:${phone.replace(/[^\d+]/g, "")}`;
}

export const NAV_LINKS = [
  { label: "Giới thiệu", href: "/about" },
  { label: "Cá nhân", href: "/services/personal" },
  { label: "Doanh nghiệp", href: "/services/corporate" },
  { label: "Luật sư", href: "/lawyers" },
  { label: "Vụ việc tiêu biểu", href: "/case-studies" },
  { label: "Kiến thức pháp lý", href: "/insights" },
  { label: "Liên hệ", href: "/contact" },
] as const;

/** The ids are stored with each lead, so rename labels freely but keep the ids. */
export const PRACTICE_AREAS = [
  { id: "corporate", label: "Doanh nghiệp & Đầu tư", icon: "🏢" },
  { id: "dispute", label: "Tranh tụng & Trọng tài", icon: "⚖️" },
  { id: "real_estate", label: "Đất đai & Bất động sản", icon: "🏡" },
  { id: "criminal", label: "Hình sự & Tố tụng", icon: "🛡️" },
  { id: "family", label: "Hôn nhân & Gia đình", icon: "👨‍👩‍👧" },
  { id: "intellectual", label: "Sở hữu trí tuệ", icon: "💡" },
  { id: "labor", label: "Lao động & Việc làm", icon: "💼" },
  { id: "other", label: "Lĩnh vực khác", icon: "📋" },
] as const;

export function practiceAreaLabel(id: string | null | undefined): string {
  return PRACTICE_AREAS.find((a) => a.id === id)?.label ?? id ?? "Chưa rõ";
}
