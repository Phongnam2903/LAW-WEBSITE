import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { CardGrid, ConsultationCta, LinkCard, ListState, PageHeader, Section } from "@/components/site/Section";
import { contentMetadata } from "@/lib/seo";
import { CATEGORY_SLUGS, getServices, isCategorySlug, serviceHref } from "@/services/public-content";

const TEXT = {
  personal: {
    title: "Dịch vụ pháp lý cho cá nhân",
    description: "Hỗ trợ cá nhân và gia đình về đất đai, hôn nhân, thừa kế, lao động, dân sự và hình sự.",
  },
  corporate: {
    title: "Dịch vụ pháp lý cho doanh nghiệp",
    description: "Đồng hành cùng doanh nghiệp về thành lập, quản trị, hợp đồng, lao động và tranh chấp.",
  },
};

export async function generateMetadata({ params }: PageProps<"/services/[category]">): Promise<Metadata> {
  const { category } = await params;
  if (!isCategorySlug(category)) return {};
  return contentMetadata(`/services/${category}`, TEXT[category].title, TEXT[category].description);
}

export default async function ServicesPage({ params }: PageProps<"/services/[category]">) {
  const { category } = await params;
  if (!isCategorySlug(category)) notFound();
  const services = await getServices(CATEGORY_SLUGS[category]);

  return (
    <>
      <PageHeader title={TEXT[category].title}>{TEXT[category].description}</PageHeader>
      <Section>
        <ListState items={services} empty="Nội dung dịch vụ đang được cập nhật." />
        <CardGrid>
          {services?.map((service) => (
            <LinkCard key={service.id} href={serviceHref(service)} title={service.title}>
              {service.summary}
            </LinkCard>
          ))}
        </CardGrid>
      </Section>
      <ConsultationCta />
    </>
  );
}
