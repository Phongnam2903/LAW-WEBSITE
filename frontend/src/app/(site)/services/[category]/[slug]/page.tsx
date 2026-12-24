import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { JsonLd } from "@/components/site/JsonLd";
import { ConsultationCta, PageHeader, Section } from "@/components/site/Section";
import { Markdown } from "@/components/ui/Markdown";
import { contentMetadata } from "@/lib/seo";
import { SITE } from "@/lib/site";
import { getService, serviceHref } from "@/services/public-content";

type Props = PageProps<"/services/[category]/[slug]">;

async function load(props: Props) {
  const { category, slug } = await props.params;
  const service = await getService(slug);
  // A service lives under its own category only, so each has one address.
  if (!service || service.category.toLowerCase() !== category) notFound();
  return service;
}

export async function generateMetadata(props: Props): Promise<Metadata> {
  const service = await load(props);
  return contentMetadata(serviceHref(service), service.title, service.summary, service.seo);
}

export default async function ServicePage(props: Props) {
  const service = await load(props);
  return (
    <>
      <JsonLd
        data={{
          "@type": "Service",
          name: service.title,
          description: service.summary ?? undefined,
          provider: { "@type": "LegalService", name: SITE.legalName, url: SITE.url },
        }}
      />
      <PageHeader title={service.title}>{service.summary}</PageHeader>
      <Section>
        <article className="max-w-3xl">
          <Markdown>{service.description}</Markdown>
        </article>
      </Section>
      <ConsultationCta />
    </>
  );
}
