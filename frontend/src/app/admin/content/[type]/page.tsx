"use client";

import { useState } from "react";
import Link from "next/link";
import { notFound, useParams } from "next/navigation";
import { CONTENT_TYPES, isContentType, type ContentItem } from "@/components/admin/content-types";
import { formatDateTime } from "@/components/admin/labels";
import { DataState, PageTitle, Pager, PublishBadge, Table } from "@/components/admin/ui";
import { useApi } from "@/components/admin/useApi";
import type { Page } from "@/types/content";

export default function ContentListPage() {
  const { type } = useParams<{ type: string }>();
  const [page, setPage] = useState(0);
  const known = isContentType(type);
  const { data, error, loading } = useApi<Page<ContentItem>>(known ? `/cms/${type}?page=${page}` : null);
  if (!known) notFound();

  return (
    <>
      <PageTitle title={CONTENT_TYPES[type].title}>
        <Link href={`/admin/content/${type}/new`} className="rounded-lg bg-navy-900 px-4 py-2 text-sm font-medium text-white hover:bg-navy-700">
          Tạo mới
        </Link>
      </PageTitle>
      <DataState loading={loading} error={error} empty={data?.items.length === 0 && "Chưa có nội dung"} />
      {data && data.items.length > 0 && (
        <>
          <Table head={["Tiêu đề", "Trạng thái", "Cập nhật"]}>
            {data.items.map((item) => (
              <tr key={item.id}>
                <td>
                  <Link href={`/admin/content/${type}/${item.id}`} className="font-medium text-navy-900 hover:underline">
                    {item.title}
                  </Link>
                  <span className="block text-xs text-charcoal-600">{item.slug}</span>
                </td>
                <td><PublishBadge published={item.isPublished} /></td>
                <td className="whitespace-nowrap">{formatDateTime(item.updatedAt)}</td>
              </tr>
            ))}
          </Table>
          <Pager {...data} onPage={setPage} />
        </>
      )}
    </>
  );
}
