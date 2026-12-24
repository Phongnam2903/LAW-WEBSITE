import type { ReactNode } from "react";
import Link from "next/link";
import { ArrowRight } from "lucide-react";

export function PageHeader({ title, children }: { title: string; children?: ReactNode }) {
  return (
    <div className="bg-navy-900 px-6 py-14 text-white">
      <div className="mx-auto max-w-7xl">
        <h1 className="max-w-3xl font-serif text-3xl font-medium sm:text-4xl">{title}</h1>
        {children && <div className="mt-4 max-w-2xl text-neutral-300">{children}</div>}
      </div>
    </div>
  );
}

export function Section({ title, href, linkLabel, children }: {
  title?: string;
  href?: string;
  linkLabel?: string;
  children: ReactNode;
}) {
  return (
    <section className="mx-auto w-full max-w-7xl px-6 py-14">
      {title && (
        <div className="mb-8 flex flex-wrap items-end justify-between gap-3">
          <h2 className="font-serif text-2xl font-semibold text-navy-900 sm:text-3xl">{title}</h2>
          {href && (
            <Link href={href} className="inline-flex items-center gap-1 text-sm font-semibold text-navy-700 hover:underline">
              {linkLabel} <ArrowRight className="h-4 w-4" />
            </Link>
          )}
        </div>
      )}
      {children}
    </section>
  );
}

export function CardGrid({ children }: { children: ReactNode }) {
  return <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">{children}</div>;
}

export function LinkCard({ href, title, meta, children }: {
  href: string;
  title: string;
  meta?: ReactNode;
  children?: ReactNode;
}) {
  return (
    <Link
      href={href}
      className="group flex flex-col rounded-xl border border-neutral-300 bg-white p-6 transition-shadow hover:shadow-md"
    >
      {meta && <div className="mb-2 text-xs text-charcoal-600">{meta}</div>}
      <h3 className="font-serif text-lg font-semibold text-navy-900 group-hover:underline">{title}</h3>
      {children && <div className="mt-2 line-clamp-3 text-sm leading-relaxed text-charcoal-600">{children}</div>}
    </Link>
  );
}

/** `items` is undefined when the API could not be reached. */
export function ListState({ items, empty }: { items: unknown[] | undefined; empty: string }) {
  if (items && items.length > 0) return null;
  return (
    <p className="rounded-xl border border-dashed border-neutral-300 bg-white p-8 text-center text-sm text-charcoal-600">
      {items ? empty : "Chưa tải được nội dung. Vui lòng thử lại sau ít phút."}
    </p>
  );
}

export function ConsultationCta() {
  return (
    <section className="bg-navy-900 px-6 py-12 text-center text-white">
      <h2 className="font-serif text-2xl font-medium">Bạn cần luật sư xem xét vụ việc của mình?</h2>
      <p className="mx-auto mt-3 max-w-xl text-sm text-neutral-300">
        Gửi mô tả ngắn và tài liệu liên quan, công ty sẽ liên hệ để sắp xếp buổi tư vấn.
      </p>
      <Link
        href="/consultation"
        className="mt-6 inline-flex items-center gap-2 rounded-lg bg-white px-6 py-3 text-sm font-semibold text-navy-900 transition-colors hover:bg-neutral-100"
      >
        Đặt lịch tư vấn <ArrowRight className="h-4 w-4" />
      </Link>
    </section>
  );
}

export function Pagination({ basePath, page, size, total }: {
  basePath: string;
  page: number;
  size: number;
  total: number;
}) {
  const last = Math.ceil(total / size) - 1;
  if (last < 1) return null;
  const linkClass = "rounded-lg border border-neutral-300 bg-white px-4 py-2 hover:bg-neutral-100";
  return (
    <nav aria-label="Phân trang" className="mt-8 flex items-center justify-center gap-4 text-sm text-navy-900">
      {page > 0 && <Link href={`${basePath}?page=${page}`} className={linkClass}>Trang trước</Link>}
      <span>Trang {page + 1}/{last + 1}</span>
      {page < last && <Link href={`${basePath}?page=${page + 2}`} className={linkClass}>Trang sau</Link>}
    </nav>
  );
}

/** `?page=` counts from 1 for visitors; the API counts from 0. */
export function pageIndex(value: string | string[] | undefined): number {
  const page = Number(value);
  return Number.isInteger(page) && page > 0 ? page - 1 : 0;
}
