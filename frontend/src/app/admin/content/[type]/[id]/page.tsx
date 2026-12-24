"use client";

import { notFound, useParams } from "next/navigation";
import { ContentEditor } from "@/components/admin/ContentEditor";
import { isContentType, type ContentItem } from "@/components/admin/content-types";
import { DataState } from "@/components/admin/ui";
import { useApi } from "@/components/admin/useApi";

export default function ContentEditorPage() {
  const { type, id } = useParams<{ type: string; id: string }>();
  const known = isContentType(type);
  const isNew = id === "new";
  const { data, error, loading, reload } = useApi<ContentItem>(known && !isNew ? `/cms/${type}/${id}` : null);
  if (!known) notFound();
  if (!isNew && !data) return <DataState loading={loading} error={error} />;
  return <ContentEditor key={id} type={type} item={data ?? null} onSaved={reload} />;
}
