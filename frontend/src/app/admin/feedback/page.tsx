"use client";

import { useState } from "react";
import { ThumbsDown, ThumbsUp } from "lucide-react";
import { formatDateTime } from "@/components/admin/labels";
import { Button, Card, DataState, ErrorText, PageTitle, Pager, Select } from "@/components/admin/ui";
import { queryString, useAction, useApi } from "@/components/admin/useApi";
import { Markdown } from "@/components/ui/Markdown";
import { authorized } from "@/services/auth";
import type { ChatFeedback } from "@/types/admin";
import type { Page } from "@/types/content";

export default function FeedbackPage() {
  const [filters, setFilters] = useState({ helpful: "false", reviewed: "false" });
  const [page, setPage] = useState(0);
  const { data, error, loading, reload } = useApi<Page<ChatFeedback>>(`/chat-feedback${queryString({ ...filters, page })}`);
  const action = useAction();

  function filter(change: Partial<typeof filters>) {
    setFilters({ ...filters, ...change });
    setPage(0);
  }

  async function review(item: ChatFeedback) {
    const body = { reviewed: !item.reviewed };
    if (await action.run(() => authorized(`/chat-feedback/${item.id}`, { method: "PATCH", body }))) reload();
  }

  return (
    <>
      <PageTitle title="Góp ý về trợ lý AI">
        <div className="w-44">
          <Select label="Đánh giá" value={filters.helpful} onChange={(helpful) => filter({ helpful })} options={{ false: "Chưa đúng", true: "Hữu ích" }} empty="Mọi đánh giá" />
        </div>
        <div className="w-44">
          <Select label="Tình trạng" value={filters.reviewed} onChange={(reviewed) => filter({ reviewed })} options={{ false: "Chưa xem xét", true: "Đã xem xét" }} empty="Tất cả" />
        </div>
      </PageTitle>
      <ErrorText>{action.error}</ErrorText>
      <DataState loading={loading} error={error} empty={data?.items.length === 0 && "Không có góp ý nào"} />
      <div className="space-y-4">
        {data?.items.map((item) => (
          <Card key={item.id}>
            <div className="flex items-start justify-between gap-4">
              <p className="flex items-center gap-2 text-xs text-charcoal-600">
                {item.helpful ? <ThumbsUp className="h-4 w-4" /> : <ThumbsDown className="h-4 w-4" />}
                {item.helpful ? "Hữu ích" : "Chưa đúng"}, {formatDateTime(item.createdAt)}
              </p>
              <Button variant="secondary" disabled={action.busy} onClick={() => review(item)}>
                {item.reviewed ? "Đánh dấu chưa xem xét" : "Đã xem xét"}
              </Button>
            </div>
            <p className="mt-2 whitespace-pre-wrap font-medium text-navy-900">{item.question}</p>
            {item.comment && <p className="mt-2 whitespace-pre-wrap text-sm">Khách viết: {item.comment}</p>}
            <details className="mt-3 text-sm">
              <summary className="cursor-pointer text-navy-700">Xem câu trả lời của trợ lý</summary>
              <div className="mt-2"><Markdown>{item.answer}</Markdown></div>
            </details>
          </Card>
        ))}
      </div>
      {data && data.items.length > 0 && <Pager {...data} onPage={setPage} />}
    </>
  );
}
