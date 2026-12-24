import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { JsonLd } from "@/components/site/JsonLd";
import { ConsultationCta, PageHeader, Section } from "@/components/site/Section";
import { Markdown } from "@/components/ui/Markdown";
import { contentMetadata, formatDate } from "@/lib/seo";
import { SITE } from "@/lib/site";
import { getBlog } from "@/services/public-content";

type Props = PageProps<"/insights/[slug]">;

async function load(props: Props) {
  const blog = await getBlog((await props.params).slug);
  if (!blog) notFound();
  return blog;
}

export async function generateMetadata(props: Props): Promise<Metadata> {
  const blog = await load(props);
  return contentMetadata(`/insights/${blog.slug}`, blog.title, blog.summary, blog.seo);
}

export default async function InsightPage(props: Props) {
  const blog = await load(props);
  return (
    <>
      <JsonLd
        data={{
          "@type": "Article",
          headline: blog.title,
          description: blog.summary ?? undefined,
          datePublished: blog.publishedAt ?? undefined,
          dateModified: blog.updatedAt,
          author: { "@type": "Person", name: blog.authorName },
          publisher: { "@type": "LegalService", name: SITE.legalName, url: SITE.url },
        }}
      />
      <PageHeader title={blog.title}>
        <p className="text-sm">
          {blog.authorName}
          {blog.publishedAt && ` · ${formatDate(blog.publishedAt)}`}
        </p>
      </PageHeader>
      <Section>
        <article className="max-w-3xl">
          <Markdown>{blog.content ?? ""}</Markdown>
        </article>
      </Section>
      <ConsultationCta />
    </>
  );
}
