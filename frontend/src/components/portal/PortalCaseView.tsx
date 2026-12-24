"use client";

import type { ChangeEvent } from "react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { ArrowLeft, Download } from "lucide-react";
import { Info } from "@/components/admin/Info";
import {
  APPOINTMENT_STATUS_LABELS, APPOINTMENT_TYPE_LABELS, CASE_STATUS_LABELS, formatDateTime, formatDay, formatMoney,
  INVOICE_STATUS_LABELS, TASK_KIND_LABELS,
} from "@/components/admin/labels";
import { Badge, Card, DataState, ErrorText } from "@/components/admin/ui";
import { useAction, useApi } from "@/components/admin/useApi";
import { PortalSignIn } from "@/components/portal/PortalSignIn";
import { MessageThread } from "@/components/shared/MessageThread";
import { PaymentDetails } from "@/components/shared/PaymentDetails";
import { portalRequest } from "@/services/portal";
import type { PortalCase } from "@/types/portal";

function CaseDocuments({ caseId, documents, closed, onChange }: {
  caseId: string;
  documents: PortalCase["documents"];
  closed: boolean;
  onChange: () => void;
}) {
  const { busy, error, run } = useAction();

  async function upload(event: ChangeEvent<HTMLInputElement>) {
    const input = event.target;
    const file = input.files?.[0];
    if (!file) return;
    const body = new FormData();
    body.append("file", file);
    if (await run(() => portalRequest(`/cases/${caseId}/documents`, { method: "POST", body }))) onChange();
    input.value = "";
  }

  async function download(id: string) {
    await run(async () => {
      const { url } = await portalRequest<{ url: string }>(`/cases/${caseId}/documents/${id}/download`);
      // Served as an attachment, so the page stays where it is.
      window.location.assign(url);
    });
  }

  return (
    <Card
      title="Tài liệu"
      actions={!closed && (
        <label className="cursor-pointer rounded-lg border border-neutral-300 px-3 py-1.5 text-sm font-medium text-navy-900 focus-within:outline-2 hover:bg-neutral-100">
          {busy ? "Đang xử lý..." : "Gửi tài liệu"}
          <input type="file" accept=".pdf,.doc,.docx,.jpg,.jpeg,.png" onChange={upload} disabled={busy} className="sr-only" />
        </label>
      )}
    >
      <ErrorText>{error}</ErrorText>
      <DataState loading={false} empty={documents.length === 0 && "Chưa có tài liệu. Bạn có thể gửi PDF, Word hoặc ảnh, tối đa 25 MB."} />
      <ul className="divide-y divide-neutral-300 text-sm">
        {documents.map((doc) => (
          <li key={doc.id} className="flex items-center justify-between gap-3 py-2.5">
            <div className="min-w-0">
              <p className="truncate font-medium text-navy-900">{doc.originalName}</p>
              <p className="text-xs text-charcoal-600">{doc.fromClient ? "Bạn gửi" : "Văn phòng gửi"}, {formatDateTime(doc.uploadedAt)}</p>
            </div>
            <button type="button" onClick={() => download(doc.id)} aria-label={`Tải về ${doc.originalName}`} className="shrink-0 rounded-lg p-2 hover:bg-neutral-100">
              <Download className="h-4 w-4" />
            </button>
          </li>
        ))}
      </ul>
    </Card>
  );
}

export function PortalCaseView() {
  const { id } = useParams<{ id: string }>();
  const { data, error, status, loading, reload } = useApi<PortalCase>(`/cases/${id}`, portalRequest);

  if (status === 401) return <PortalSignIn onSignedIn={reload} />;
  if (!data) return <DataState loading={loading} error={error} />;
  const closed = data.summary.status === "CLOSED";

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <Link href="/portal" className="inline-flex items-center gap-1.5 text-sm text-navy-700 hover:underline">
          <ArrowLeft className="h-4 w-4" />
          Tất cả hồ sơ
        </Link>
        <Badge tone={data.summary.status}>{CASE_STATUS_LABELS[data.summary.status]}</Badge>
      </div>
      <h2 className="font-serif text-2xl font-semibold text-navy-900">{data.summary.title}</h2>
      <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
        <Card title="Thông tin hồ sơ">
          <Info
            items={[
              ["Mã yêu cầu", data.summary.referenceCode],
              ["Luật sư phụ trách", data.lawyers.join(", ") || "Đang phân công"],
              ["Ngày mở", formatDateTime(data.summary.openedAt)],
              ...(data.closedAt ? [["Ngày đóng", formatDateTime(data.closedAt)] as [string, string]] : []),
            ]}
          />
        </Card>
        <Card title="Lịch hẹn">
          <DataState loading={false} empty={data.appointments.length === 0 && "Chưa có lịch hẹn"} />
          <ul className="divide-y divide-neutral-300 text-sm">
            {data.appointments.map((a, i) => (
              <li key={i} className="flex justify-between gap-4 py-2.5">
                <span>
                  <span className="font-medium text-navy-900">{formatDateTime(a.scheduledAt)}</span>
                  <span className="block text-xs text-charcoal-600">
                    {APPOINTMENT_TYPE_LABELS[a.appointmentType]}, {a.durationMinutes} phút{a.locationOrLink && `, ${a.locationOrLink}`}
                  </span>
                </span>
                <Badge tone={a.status}>{APPOINTMENT_STATUS_LABELS[a.status]}</Badge>
              </li>
            ))}
          </ul>
        </Card>
      </div>
      {data.milestones.length > 0 && (
        <Card title="Mốc thời gian">
          <ul className="divide-y divide-neutral-300 text-sm">
            {data.milestones.map((m, i) => (
              <li key={i} className="flex justify-between gap-4 py-2.5">
                <span>
                  <span className="font-medium text-navy-900">{m.title}</span>
                  <span className="block text-xs text-charcoal-600">{TASK_KIND_LABELS[m.kind]}</span>
                </span>
                <span className="whitespace-nowrap">{m.completed ? "Đã xong" : formatDateTime(m.dueAt)}</span>
              </li>
            ))}
          </ul>
        </Card>
      )}
      {data.invoices.length > 0 && (
        <Card title="Phí dịch vụ">
          <ul className="divide-y divide-neutral-300 text-sm">
            {data.invoices.map((invoice) => (
              <li key={invoice.id} className="py-4 first:pt-0 last:pb-0">
                <div className="flex justify-between gap-4">
                  <span>
                    <span className="font-medium text-navy-900">{invoice.description}</span>
                    <span className="block text-xs text-charcoal-600">
                      {invoice.code}{invoice.dueDate && `, hạn ${formatDay(invoice.dueDate)}`}
                    </span>
                  </span>
                  <span className="text-right">
                    <span className="block font-semibold tabular-nums">{formatMoney(invoice.amount)}</span>
                    <Badge tone={invoice.status}>{INVOICE_STATUS_LABELS[invoice.status]}</Badge>
                  </span>
                </div>
                {invoice.payment && (
                  <div className="mt-4 space-y-3">
                    <PaymentDetails payment={invoice.payment} amount={invoice.amount} />
                    <p className="text-xs text-charcoal-600">
                      Quét mã bằng ứng dụng ngân hàng. Trạng thái đổi sang đã thanh toán sau khi văn phòng đối soát.
                    </p>
                  </div>
                )}
              </li>
            ))}
          </ul>
        </Card>
      )}
      <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
        <CaseDocuments caseId={id} documents={data.documents} closed={closed} onChange={reload} />
        <Card title="Trao đổi với luật sư">
          <MessageThread
            messages={data.messages.map((m) => ({ ...m, author: m.authorName ?? "Bạn", own: m.authorName === null }))}
            closedNote={closed ? "Hồ sơ đã đóng. Vui lòng liên hệ văn phòng nếu cần hỗ trợ thêm." : undefined}
            onSend={async (content) => {
              await portalRequest(`/cases/${id}/messages`, { method: "POST", body: { content } });
              reload();
            }}
          />
        </Card>
      </div>
    </div>
  );
}
