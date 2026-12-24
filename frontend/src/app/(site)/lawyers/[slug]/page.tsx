import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { JsonLd } from "@/components/site/JsonLd";
import { Portrait } from "@/components/site/LawyerCard";
import { ConsultationCta, Section } from "@/components/site/Section";
import { Markdown } from "@/components/ui/Markdown";
import { contentMetadata } from "@/lib/seo";
import { SITE } from "@/lib/site";
import { getLawyer, mediaUrl } from "@/services/public-content";

type Props = PageProps<"/lawyers/[slug]">;

async function load(props: Props) {
  const lawyer = await getLawyer((await props.params).slug);
  if (!lawyer) notFound();
  return lawyer;
}

export async function generateMetadata(props: Props): Promise<Metadata> {
  const lawyer = await load(props);
  return contentMetadata(
    `/lawyers/${lawyer.slug}`,
    lawyer.name,
    [lawyer.professionalTitle, lawyer.practiceAreas.join(", ")].filter(Boolean).join(". "),
    lawyer.seo,
    lawyer.portraitUrl ? mediaUrl(lawyer.portraitUrl) : undefined
  );
}

export default async function LawyerPage(props: Props) {
  const lawyer = await load(props);
  const parts = [
    { title: "Giới thiệu", text: lawyer.biography },
    { title: "Kinh nghiệm", text: lawyer.experience },
    { title: "Bằng cấp và chứng chỉ", text: lawyer.qualifications },
  ];
  return (
    <>
      <JsonLd
        data={{
          "@type": "Person",
          name: lawyer.name,
          jobTitle: lawyer.professionalTitle ?? undefined,
          image: lawyer.portraitUrl ? mediaUrl(lawyer.portraitUrl) : undefined,
          knowsAbout: lawyer.practiceAreas,
          worksFor: { "@type": "LegalService", name: SITE.legalName, url: SITE.url },
        }}
      />
      <Section>
        <div className="grid gap-10 md:grid-cols-[280px_1fr]">
          <Portrait lawyer={lawyer} className="aspect-3/4 w-full max-w-xs rounded-xl" />
          <div>
            <h1 className="font-serif text-3xl font-semibold text-navy-900 sm:text-4xl">{lawyer.name}</h1>
            <p className="mt-2 text-charcoal-600">{lawyer.professionalTitle}</p>
            <ul className="mt-4 flex flex-wrap gap-2">
              {lawyer.practiceAreas.map((area) => (
                <li key={area} className="rounded-pill bg-navy-900/5 px-3 py-1 text-xs font-medium text-navy-900">
                  {area}
                </li>
              ))}
            </ul>
            {parts.map(
              ({ title, text }) =>
                text && (
                  <section key={title} className="mt-8">
                    <h2 className="mb-2 font-serif text-xl font-semibold text-navy-900">{title}</h2>
                    <Markdown>{text}</Markdown>
                  </section>
                )
            )}
          </div>
        </div>
      </Section>
      <ConsultationCta />
    </>
  );
}
