import {
  CardGrid, ConsultationCta, LinkCard, ListState, PageHeader, pageIndex, Pagination, Section,
} from "@/components/site/Section";
import { contentMetadata } from "@/lib/seo";
import { getCaseStudies } from "@/services/public-content";

const DESCRIPTION =
  "Bối cảnh, thách thức và hướng xử lý của những vụ việc đã được ẩn danh. Kết quả trước đây không bảo đảm kết quả tương tự.";

export const metadata = contentMetadata("/case-studies", "Vụ việc tiêu biểu", DESCRIPTION);

export default async function CaseStudiesPage({ searchParams }: PageProps<"/case-studies">) {
  const studies = await getCaseStudies(pageIndex((await searchParams).page));
  return (
    <>
      <PageHeader title="Vụ việc tiêu biểu">{DESCRIPTION}</PageHeader>
      <Section>
        <ListState items={studies?.items} empty="Nội dung đang được cập nhật." />
        <CardGrid>
          {studies?.items.map((study) => (
            <LinkCard key={study.id} href={`/case-studies/${study.slug}`} title={study.title}>
              {study.background}
            </LinkCard>
          ))}
        </CardGrid>
        {studies && <Pagination basePath="/case-studies" {...studies} />}
      </Section>
      <ConsultationCta />
    </>
  );
}
