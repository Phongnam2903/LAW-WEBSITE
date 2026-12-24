import { JsonLd } from "@/components/site/JsonLd";
import { LawyerCard } from "@/components/site/LawyerCard";
import { ProcessSteps } from "@/components/site/ProcessSteps";
import { CardGrid, ConsultationCta, LinkCard, Section } from "@/components/site/Section";
import { SiteFooter } from "@/components/site/SiteFooter";
import { HeroSection } from "@/components/shared/HeroSection";
import { formatDate } from "@/lib/seo";
import { SITE } from "@/lib/site";
import { getBlogs, getCaseStudies, getLawyers, getServices, serviceHref } from "@/services/public-content";

export const revalidate = 60;

/** Sections without published content are left out rather than shown empty. */
export default async function RootPage() {
  const [services, lawyers, studies, blogs] = await Promise.all([
    getServices(), getLawyers(), getCaseStudies(0, 3), getBlogs(0, 3),
  ]);

  return (
    <>
      <JsonLd
        data={{
          "@type": "LegalService",
          name: SITE.legalName,
          url: SITE.url,
          telephone: SITE.phone,
          address: SITE.address,
          openingHours: SITE.hours,
        }}
      />
      <HeroSection />
      <main className="bg-neutral-100 text-charcoal-900">
        {services && services.length > 0 && (
          <Section title="Lĩnh vực hành nghề" href="/services/personal" linkLabel="Xem tất cả">
            <CardGrid>
              {services.slice(0, 6).map((service) => (
                <LinkCard
                  key={service.id}
                  href={serviceHref(service)}
                  title={service.title}
                  meta={service.category === "PERSONAL" ? "Cá nhân" : "Doanh nghiệp"}
                >
                  {service.summary}
                </LinkCard>
              ))}
            </CardGrid>
          </Section>
        )}

        <div className="bg-white">
          <ProcessSteps />
        </div>

        {lawyers && lawyers.length > 0 && (
          <Section title="Đội ngũ luật sư" href="/lawyers" linkLabel="Xem tất cả">
            <CardGrid>
              {lawyers.slice(0, 3).map((lawyer) => <LawyerCard key={lawyer.slug} lawyer={lawyer} />)}
            </CardGrid>
          </Section>
        )}

        {studies && studies.items.length > 0 && (
          <Section title="Vụ việc tiêu biểu" href="/case-studies" linkLabel="Xem tất cả">
            <CardGrid>
              {studies.items.map((study) => (
                <LinkCard key={study.id} href={`/case-studies/${study.slug}`} title={study.title}>
                  {study.background}
                </LinkCard>
              ))}
            </CardGrid>
          </Section>
        )}

        {blogs && blogs.items.length > 0 && (
          <Section title="Kiến thức pháp lý" href="/insights" linkLabel="Xem tất cả">
            <CardGrid>
              {blogs.items.map((blog) => (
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
          </Section>
        )}
        <ConsultationCta />
      </main>
      <SiteFooter />
    </>
  );
}
