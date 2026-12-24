"use client";

import type { ChangeEvent } from "react";
import { Download, Eye, EyeOff, Trash2 } from "lucide-react";
import { formatDateTime } from "@/components/admin/labels";
import { useUser } from "@/components/admin/session";
import { Card, DataState, ErrorText } from "@/components/admin/ui";
import { useAction, useApi } from "@/components/admin/useApi";
import { authorized } from "@/services/auth";
import type { LegalDocument } from "@/types/admin";

export function Documents({ target, readOnly = false, onChange }: {
  /** Exactly one of the two. */
  target: { caseId: string } | { leadId: string };
  readOnly?: boolean;
  onChange?: () => void;
}) {
  const query = new URLSearchParams(target).toString();
  const { data, error, loading, reload } = useApi<LegalDocument[]>(`/documents?${query}`);
  const action = useAction();
  const canDelete = useUser().roleId !== "LAWYER";

  async function upload(event: ChangeEvent<HTMLInputElement>) {
    const input = event.target;
    const file = input.files?.[0];
    if (!file) return;
    const body = new FormData();
    body.append("file", file);
    if (await action.run(() => authorized(`/documents?${query}`, { method: "POST", body }))) {
      reload();
      onChange?.();
    }
    input.value = "";
  }

  async function download(id: string) {
    await action.run(async () => {
      const { url } = await authorized<{ url: string }>(`/documents/${id}/download`);
      // The link is served as an attachment, so the page stays where it is.
      window.location.assign(url);
    });
  }

  async function share(doc: LegalDocument) {
    const body = { clientVisible: !doc.clientVisible };
    if (await action.run(() => authorized(`/documents/${doc.id}`, { method: "PATCH", body }))) reload();
  }

  async function remove(doc: LegalDocument) {
    if (!window.confirm(`Xóa "${doc.originalName}" khỏi danh sách?`)) return;
    if (await action.run(() => authorized(`/documents/${doc.id}`, { method: "DELETE" }))) reload();
  }

  return (
    <Card
      title="Tài liệu"
      actions={
        !readOnly && (
          <label className="cursor-pointer rounded-lg border border-neutral-300 px-3 py-1.5 text-sm font-medium text-navy-900 focus-within:outline-2 hover:bg-neutral-100">
            {action.busy ? "Đang xử lý..." : "Tải lên"}
            <input
              type="file"
              accept=".pdf,.doc,.docx,.jpg,.jpeg,.png"
              onChange={upload}
              disabled={action.busy}
              className="sr-only"
            />
          </label>
        )
      }
    >
      <ErrorText>{action.error}</ErrorText>
      <DataState loading={loading} error={error} empty={data?.length === 0 && "Chưa có tài liệu"} />
      <ul className="divide-y divide-neutral-300 text-sm">
        {data?.map((doc) => (
          <li key={doc.id} className="flex items-center justify-between gap-3 py-2.5">
            <div className="min-w-0">
              <p className="truncate font-medium text-navy-900">{doc.originalName}</p>
              <p className="text-xs text-charcoal-600">
                {Math.max(1, Math.round(doc.sizeBytes / 1024))} KB · {doc.uploadedBy?.fullName ?? "Khách gửi"} ·{" "}
                {formatDateTime(doc.uploadedAt)}
                {"caseId" in target && doc.clientVisible && " · Khách xem được"}
              </p>
            </div>
            <div className="flex shrink-0 gap-1">
              {"caseId" in target && !readOnly && (
                <button
                  type="button"
                  disabled={action.busy}
                  onClick={() => share(doc)}
                  aria-pressed={doc.clientVisible}
                  aria-label={`Cho khách xem ${doc.originalName}`}
                  title={doc.clientVisible ? "Khách đang xem được. Bấm để ẩn." : "Khách không xem được. Bấm để chia sẻ."}
                  className="rounded-lg p-2 hover:bg-neutral-100"
                >
                  {doc.clientVisible ? <Eye className="h-4 w-4" /> : <EyeOff className="h-4 w-4" />}
                </button>
              )}
              <button type="button" onClick={() => download(doc.id)} aria-label={`Tải về ${doc.originalName}`} className="rounded-lg p-2 hover:bg-neutral-100">
                <Download className="h-4 w-4" />
              </button>
              {canDelete && (
                <button type="button" onClick={() => remove(doc)} aria-label={`Xóa ${doc.originalName}`} className="rounded-lg p-2 text-danger-600 hover:bg-neutral-100">
                  <Trash2 className="h-4 w-4" />
                </button>
              )}
            </div>
          </li>
        ))}
      </ul>
    </Card>
  );
}
