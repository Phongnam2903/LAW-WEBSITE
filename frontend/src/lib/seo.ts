import type { Metadata } from "next";
import { SITE } from "@/lib/site";
import type { Seo } from "@/types/content";

/** What the editor configured wins; the page's own title and summary fill the gaps. */
export function contentMetadata(
  path: string,
  title: string,
  description: string | null | undefined,
  seo?: Seo | null,
  image?: string
): Metadata {
  const metaTitle = seo?.metaTitle || title;
  const metaDescription = seo?.metaDescription || description || undefined;
  const ogImage = seo?.ogImageUrl || image;
  return {
    title: metaTitle,
    description: metaDescription,
    alternates: { canonical: seo?.canonicalUrl || path },
    openGraph: {
      title: seo?.ogTitle || metaTitle,
      description: seo?.ogDescription || metaDescription,
      url: path,
      siteName: SITE.legalName,
      locale: "vi_VN",
      type: "website",
      ...(ogImage ? { images: [ogImage] } : {}),
    },
  };
}

export function formatDate(iso: string): string {
  return new Date(iso).toLocaleDateString("vi-VN", { timeZone: "Asia/Ho_Chi_Minh" });
}
