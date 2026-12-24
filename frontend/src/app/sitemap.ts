import type { MetadataRoute } from "next";
import { SITE } from "@/lib/site";
import { getBlogs, getCaseStudies, getLawyers, getServices, serviceHref } from "@/services/public-content";

export const revalidate = 3600;

export default async function sitemap(): Promise<MetadataRoute.Sitemap> {
  const [services, lawyers, blogs, studies] = await Promise.all([
    getServices(), getLawyers(), getBlogs(0, 100), getCaseStudies(0, 100),
  ]);
  const pages = ["", "/about", "/services/personal", "/services/corporate", "/lawyers", "/case-studies",
    "/insights", "/contact", "/consultation", "/chat", "/privacy"];
  return [
    ...pages.map((path) => ({ url: `${SITE.url}${path}` })),
    ...(services ?? []).map((s) => ({ url: `${SITE.url}${serviceHref(s)}`, lastModified: s.updatedAt })),
    ...(lawyers ?? []).map((l) => ({ url: `${SITE.url}/lawyers/${l.slug}` })),
    ...(blogs?.items ?? []).map((b) => ({ url: `${SITE.url}/insights/${b.slug}`, lastModified: b.updatedAt })),
    ...(studies?.items ?? []).map((c) => ({ url: `${SITE.url}/case-studies/${c.slug}`, lastModified: c.updatedAt })),
  ];
}
