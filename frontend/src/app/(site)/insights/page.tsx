import {
  CardGrid, ConsultationCta, LinkCard, ListState, PageHeader, pageIndex, Pagination, Section,
} from "@/components/site/Section";
import { contentMetadata, formatDate } from "@/lib/seo";
import { getBlogs } from "@/services/public-content";

const DESCRIPTION = "Bài viết phổ biến kiến thức pháp luật, hướng dẫn thủ tục và cập nhật quy định mới.";

export const metadata = contentMetadata("/insights", "Kiến thức pháp lý", DESCRIPTION);

export default async function InsightsPage({ searchParams }: PageProps<"/insights">) {
  const blogs = await getBlogs(pageIndex((await searchParams).page));
  return (
    <>
      <PageHeader title="Kiến thức pháp lý">{DESCRIPTION}</PageHeader>
      <Section>
        <ListState items={blogs?.items} empty="Chưa có bài viết nào." />
        <CardGrid>
          {blogs?.items.map((blog) => (
            <LinkCard
              key={blog.id}
              href={`/insights/${blog.slug}`}
              title={blog.title}
              meta={blog.publishedAt && formatDate(blog.publishedAt)}
            >
              {blog.summary}
            </LinkCard>
          ))}
        </CardGrid>
        {blogs && <Pagination basePath="/insights" {...blogs} />}
      </Section>
      <ConsultationCta />
    </>
  );
}
