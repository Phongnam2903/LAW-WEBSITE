import type { Metadata } from "next";
import { CardGrid, ConsultationCta, LinkCard, PageHeader, Section } from "@/components/site/Section";
import { searchContent, serviceHref } from "@/services/public-content";

export const metadata: Metadata = { title: "Tìm kiếm", robots: { index: false } };

export default async function SearchPage({ searchParams }: PageProps<"/search">) {
  const { q } = await searchParams;
  const term = (typeof q === "string" ? q : "").trim();
  const searchable = term.length >= 2 && term.length <= 100;
  const result = searchable ? await searchContent(term) : undefined;
  const groups = result
    ? [
        { title: "Dịch vụ", items: result.services.map((s) => ({ href: serviceHref(s), title: s.title, text: s.summary })) },
        { title: "Bài viết", items: result.blogs.map((b) => ({ href: `/insights/${b.slug}`, title: b.title, text: b.summary })) },
        { title: "Vụ việc tiêu biểu", items: result.caseStudies.map((c) => ({ href: `/case-studies/${c.slug}`, title: c.title, text: null })) },
      ].filter((group) => group.items.length > 0)
    : [];

  return (
    <>
      <PageHeader title="Tìm kiếm">
        <form action="/search" className="flex gap-2">
          <input
            type="search"
            name="q"
            defaultValue={term}
            minLength={2}
            maxLength={100}
            required
            aria-label="Từ khóa"
            placeholder="Ví dụ: thừa kế, ly hôn, thành lập công ty"
            className="min-w-0 flex-1 rounded-lg bg-white px-4 py-3 text-sm text-charcoal-900 outline-none"
          />
          <button type="submit" className="rounded-lg bg-gold-600 px-5 text-sm font-semibold text-navy-900">Tìm</button>
        </form>
      </PageHeader>
      {groups.length === 0 && (
        <Section>
          <p className="text-center text-charcoal-600">
            {!searchable
              ? "Nhập từ khóa từ 2 đến 100 ký tự để tìm dịch vụ, bài viết và vụ việc tiêu biểu."
              : result
                ? `Không có kết quả cho "${term}".`
                : "Chưa tìm được. Vui lòng thử lại sau ít phút."}
          </p>
        </Section>
      )}
      {groups.map((group) => (
        <Section key={group.title} title={group.title}>
          <CardGrid>
            {group.items.map((item) => <LinkCard key={item.href} href={item.href} title={item.title}>{item.text}</LinkCard>)}
          </CardGrid>
        </Section>
      ))}
      <ConsultationCta />
    </>
  );
}
