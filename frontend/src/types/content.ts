export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  total: number;
}

export interface Seo {
  metaTitle: string | null;
  metaDescription: string | null;
  canonicalUrl: string | null;
  ogTitle: string | null;
  ogDescription: string | null;
  ogImageUrl: string | null;
}

export type ServiceCategory = "PERSONAL" | "CORPORATE";

export interface LegalService {
  id: string;
  title: string;
  slug: string;
  category: ServiceCategory;
  summary: string | null;
  description: string;
  isPublished: boolean;
  updatedAt: string;
  seo: Seo | null;
}

export interface Blog {
  id: string;
  title: string;
  slug: string;
  summary: string | null;
  /** Absent in lists. */
  content: string | null;
  authorName: string;
  isPublished: boolean;
  publishedAt: string | null;
  updatedAt: string;
  seo: Seo | null;
}

export interface CaseStudy {
  id: string;
  title: string;
  slug: string;
  background: string;
  challenges: string;
  legalStrategy: string;
  outcomes: string;
  isPublished: boolean;
  approvedAt: string | null;
  updatedAt: string;
  seo: Seo | null;
}

export interface PublicLawyer {
  name: string;
  slug: string;
  professionalTitle: string | null;
  practiceAreas: string[];
  biography: string | null;
  experience: string | null;
  qualifications: string | null;
  portraitUrl: string | null;
  seo: Seo | null;
}
