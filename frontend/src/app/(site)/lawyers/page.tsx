import { LawyerCard } from "@/components/site/LawyerCard";
import { CardGrid, ConsultationCta, ListState, PageHeader, Section } from "@/components/site/Section";
import { contentMetadata } from "@/lib/seo";
import { getLawyers } from "@/services/public-content";

const DESCRIPTION = "Thông tin chuyên môn, kinh nghiệm và lĩnh vực hành nghề của đội ngũ luật sư.";

export const metadata = contentMetadata("/lawyers", "Đội ngũ luật sư", DESCRIPTION);

export default async function LawyersPage() {
  const lawyers = await getLawyers();
  return (
    <>
      <PageHeader title="Đội ngũ luật sư">{DESCRIPTION}</PageHeader>
      <Section>
        <ListState items={lawyers} empty="Hồ sơ luật sư đang được cập nhật." />
        <CardGrid>
          {lawyers?.map((lawyer) => <LawyerCard key={lawyer.slug} lawyer={lawyer} />)}
        </CardGrid>
      </Section>
      <ConsultationCta />
    </>
  );
}
