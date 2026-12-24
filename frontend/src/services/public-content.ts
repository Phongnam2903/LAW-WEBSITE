import { env } from "@/config/env";
import type { Blog, CaseStudy, LegalService, Page, PublicLawyer, ServiceCategory } from "@/types/content";

const REVALIDATE_SECONDS = 60;

/** Null means the item is not published. Any other failure throws, so it is never cached as "not found". */
async function fetchContent<T>(path: string, options: RequestInit = { next: { revalidate: REVALIDATE_SECONDS } }): Promise<T | null> {
  const response = await fetch(`${env.apiInternalUrl}/api/v1${path}`, options);
  if (response.status === 404) return null;
  if (!response.ok) throw new Error(`GET ${path} responded with ${response.status}`);
  return response.json();
}

/** Lists fall back to `undefined`, so one unavailable section does not take the page down. */
async function fetchList<T>(path: string, options?: RequestInit): Promise<T | undefined> {
  try {
    return (await fetchContent<T>(path, options)) ?? undefined;
  } catch (error) {
    console.error("Không tải được nội dung:", error);
    return undefined;
  }
}

export const getServices = (category?: ServiceCategory) =>
  fetchList<LegalService[]>(`/services${category ? `?category=${category}` : ""}`);
export const getService = (slug: string) =>
  fetchContent<LegalService>(`/services/${encodeURIComponent(slug)}`);
export const getLawyers = () => fetchList<PublicLawyer[]>("/lawyers");
export const getLawyer = (slug: string) =>
  fetchContent<PublicLawyer>(`/lawyers/${encodeURIComponent(slug)}`);
export const getBlogs = (page = 0, size = 9) =>
  fetchList<Page<Blog>>(`/blogs?page=${page}&size=${size}`);
export const getBlog = (slug: string) => fetchContent<Blog>(`/blogs/${encodeURIComponent(slug)}`);
export const getCaseStudies = (page = 0, size = 9) =>
  fetchList<Page<CaseStudy>>(`/case-studies?page=${page}&size=${size}`);
export const getCaseStudy = (slug: string) =>
  fetchContent<CaseStudy>(`/case-studies/${encodeURIComponent(slug)}`);

/** Not cached: every visitor types something else. */
export const searchContent = (term: string) =>
  fetchList<{ services: LegalService[]; blogs: Blog[]; caseStudies: CaseStudy[] }>(
    `/search?q=${encodeURIComponent(term)}`, { cache: "no-store" }
  );

export const CATEGORY_SLUGS = { personal: "PERSONAL", corporate: "CORPORATE" } as const;
export type CategorySlug = keyof typeof CATEGORY_SLUGS;

export function isCategorySlug(value: string): value is CategorySlug {
  return value === "personal" || value === "corporate";
}

export function serviceHref(service: Pick<LegalService, "category" | "slug">): string {
  return `/services/${service.category.toLowerCase()}/${service.slug}`;
}

export function mediaUrl(path: string): string {
  return path.startsWith("/") ? `${env.apiBaseUrl}${path}` : path;
}
