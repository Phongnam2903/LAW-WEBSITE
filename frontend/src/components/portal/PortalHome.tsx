"use client";

import Link from "next/link";
import { PortalSignIn } from "@/components/portal/PortalSignIn";
import { CASE_STATUS_LABELS, formatDateTime } from "@/components/admin/labels";
import { Badge, Button, Card, DataState, ErrorText } from "@/components/admin/ui";
import { useAction, useApi } from "@/components/admin/useApi";
import { practiceAreaLabel } from "@/lib/site";
import { portalRequest } from "@/services/portal";
import type { LeadStatus } from "@/types/admin";
import type { PortalOverview } from "@/types/portal";

/** The staff's own wording ("Đủ điều kiện", "Không tiếp tục") is not meant for clients. */
const REQUEST_LABELS: Record<LeadStatus, string> = {
  NEW: "Đã tiếp nhận",
  CONTACTED: "Đã liên hệ",
  QUALIFIED: "Đang xem xét",
  CONVERTED: "Đã mở hồ sơ",
  LOST: "Đã kết thúc",
};

export function PortalHome() {
  const { data, error, status, loading, reload } = useApi<PortalOverview>("/overview", portalRequest);
  const action = useAction();

  if (status === 401) return <PortalSignIn onSignedIn={reload} />;
  if (!data) return <DataState loading={loading} error={error} />;

  async function signOut() {
    if (await action.run(() => portalRequest("/auth/sign-out", { method: "POST" }))) reload();
  }

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3 text-sm">
        <span>Đang xem với email <strong>{data.email}</strong></span>
        <Button variant="secondary" disabled={action.busy} onClick={signOut}>Đăng xuất</Button>
      </div>
      <ErrorText>{action.error}</ErrorText>
      <Card title="Hồ sơ vụ việc">
        <DataState loading={false} empty={data.cases.length === 0 && "Chưa có hồ sơ nào. Hồ sơ xuất hiện ở đây khi luật sư mở cho bạn xem."} />
        <ul className="divide-y divide-neutral-300">
          {data.cases.map((c) => (
            <li key={c.id}>
              <Link href={`/portal/cases/${c.id}`} className="group flex items-center justify-between gap-4 py-3">
                <span>
                  <span className="font-medium text-navy-900 group-hover:underline">{c.title}</span>
                  <span className="block text-xs text-charcoal-600">Mã {c.referenceCode}, mở ngày {formatDateTime(c.openedAt)}</span>
                </span>
                <Badge tone={c.status}>{CASE_STATUS_LABELS[c.status]}</Badge>
              </Link>
            </li>
          ))}
        </ul>
      </Card>
      <Card title="Yêu cầu tư vấn đã gửi">
        <DataState loading={false} empty={data.requests.length === 0 && "Chưa có yêu cầu nào"} />
        <ul className="divide-y divide-neutral-300 text-sm">
          {data.requests.map((r) => (
            <li key={r.referenceCode} className="flex items-center justify-between gap-4 py-3">
              <span>
                <span className="font-medium text-navy-900">{r.referenceCode}</span>
                <span className="block text-xs text-charcoal-600">{practiceAreaLabel(r.practiceArea)}, gửi {formatDateTime(r.createdAt)}</span>
              </span>
              <Badge tone={r.status === "LOST" ? "CLOSED" : r.status}>{REQUEST_LABELS[r.status]}</Badge>
            </li>
          ))}
        </ul>
      </Card>
    </div>
  );
}
