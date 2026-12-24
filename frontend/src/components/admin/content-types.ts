export interface ContentField {
  name: string;
  label: string;
  kind: "text" | "markdown" | "category";
  required?: boolean;
  maxLength?: number;
  hint?: string;
}

const TITLE: ContentField = { name: "title", label: "Tiêu đề", kind: "text", required: true, maxLength: 255 };
const SLUG: ContentField = {
  name: "slug", label: "Đường dẫn", kind: "text", maxLength: 200,
  hint: "Để trống để tạo từ tiêu đề. Đổi đường dẫn làm hỏng liên kết cũ.",
};
const SUMMARY: ContentField = { name: "summary", label: "Tóm tắt", kind: "text", maxLength: 500 };

export const CONTENT_TYPES = {
  services: {
    title: "Dịch vụ",
    seoTarget: "SERVICE",
    /** Case studies are published by an administrator instead, once reviewed. */
    editorPublishes: true,
    fields: [
      TITLE, SLUG,
      { name: "category", label: "Nhóm khách hàng", kind: "category" },
      SUMMARY,
      { name: "description", label: "Nội dung", kind: "markdown", required: true },
    ] as ContentField[],
  },
  blogs: {
    title: "Bài viết",
    seoTarget: "BLOG",
    editorPublishes: true,
    fields: [
      TITLE, SLUG, SUMMARY,
      { name: "content", label: "Nội dung", kind: "markdown", required: true, maxLength: 200000 },
    ] as ContentField[],
  },
  "case-studies": {
    title: "Vụ việc tiêu biểu",
    seoTarget: "CASE_STUDY",
    editorPublishes: false,
    fields: [
      TITLE, SLUG,
      { name: "background", label: "Bối cảnh", kind: "markdown", required: true },
      { name: "challenges", label: "Thách thức", kind: "markdown", required: true },
      { name: "legalStrategy", label: "Chiến lược pháp lý", kind: "markdown", required: true },
      { name: "outcomes", label: "Kết quả", kind: "markdown", required: true },
    ] as ContentField[],
  },
} as const;

export type ContentType = keyof typeof CONTENT_TYPES;

export function isContentType(value: string): value is ContentType {
  return Object.hasOwn(CONTENT_TYPES, value);
}

export interface ContentItem {
  id: string;
  title: string;
  slug: string;
  category?: "PERSONAL" | "CORPORATE";
  isPublished: boolean;
  updatedAt: string;
  [field: string]: unknown;
}

export function publicHref(type: ContentType, item: ContentItem): string {
  if (type === "services") return `/services/${item.category?.toLowerCase()}/${item.slug}`;
  return type === "blogs" ? `/insights/${item.slug}` : `/case-studies/${item.slug}`;
}
