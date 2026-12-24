import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { ConsultationCta, PageHeader, Section } from "@/components/site/Section";
import { Markdown } from "@/components/ui/Markdown";
import { contentMetadata } from "@/lib/seo";
import { getCaseStudy } from "@/services/public-content";

type Props = PageProps<"/case-studies/[slug]">;

async function load(props: Props) {
  const study = await getCaseStudy((await props.params).slug);
  if (!study) notFound();
  return study;
}

export async function generateMetadata(props: Props): Promise<Metadata> {
  const study = await load(props);
  return contentMetadata(`/case-studies/${study.slug}`, study.title, study.background.slice(0, 160), study.seo);
}

export default async function CaseStudyPage(props: Props) {
  const study = await load(props);
  const parts = [
    ["Bối cảnh vụ việc", study.background],
    ["Thách thức", study.challenges],
    ["Chiến lược pháp lý", study.legalStrategy],
    ["Kết quả", study.outcomes],
  ];
  return (
    <>
      <PageHeader title={study.title} />
      <Section>
        <article className="max-w-3xl space-y-8">
          {parts.map(([title, text]) => (
            <section key={title}>
              <h2 className="mb-2 font-serif text-xl font-semibold text-navy-900">{title}</h2>
              <Markdown>{text}</Markdown>
            </section>
          ))}
          <p className="border-t border-neutral-300 pt-4 text-xs text-charcoal-600">
            Thông tin nhận diện khách hàng đã được lược bỏ. Mỗi vụ việc có tình tiết riêng, kết quả nêu trên không bảo đảm
            kết quả của vụ việc khác.
          </p>
        </article>
      </Section>
      <ConsultationCta />
    </>
  );
}
