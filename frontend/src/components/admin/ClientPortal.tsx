"use client";

import { MessageThread } from "@/components/shared/MessageThread";
import { Button, Card, DataState, ErrorText } from "@/components/admin/ui";
import { useAction, useApi } from "@/components/admin/useApi";
import { authorized } from "@/services/auth";
import type { CaseMessage, LegalCase, Lead } from "@/types/admin";

export function PortalAccess({ legalCase, lead, onChange }: { legalCase: LegalCase; lead: Lead; onChange: () => void }) {
  const { busy, error, run } = useAction();
  const open = legalCase.portalEnabled;

  async function toggle() {
    const question = open
      ? "Đóng cổng khách hàng của hồ sơ này? Khách sẽ không xem được hồ sơ nữa."
      : `Mở hồ sơ này cho ${lead.email} xem? Hệ thống sẽ gửi email mời khách đăng nhập.`;
    if (!window.confirm(question)) return;
    if (await run(() => authorized(`/cases/${legalCase.id}`, { method: "PATCH", body: { portalEnabled: !open } }))) onChange();
  }

  return (
    <Card title="Cổng khách hàng">
      <p className="mb-3 text-sm text-charcoal-600">
        {open
          ? `${lead.email} đang xem được tiến độ, lịch hẹn, phiếu thu phí, tin nhắn và những tài liệu, thời hạn bạn chọn chia sẻ.`
          : lead.email
            ? "Khách chưa xem được hồ sơ này."
            : "Hồ sơ chưa có email của khách. Thêm email ở trang yêu cầu tư vấn để mở cổng."}
      </p>
      <ErrorText>{error}</ErrorText>
      <Button variant="secondary" disabled={busy || (!open && !lead.email)} onClick={toggle}>
        {open ? "Đóng cổng" : "Mở cho khách xem"}
      </Button>
    </Card>
  );
}

export function CaseMessages({ legalCase }: { legalCase: LegalCase }) {
  const path = `/cases/${legalCase.id}/messages`;
  const { data, error, loading, reload } = useApi<CaseMessage[]>(path);
  if (!legalCase.portalEnabled && !data?.length) return null;

  return (
    <Card title="Tin nhắn với khách">
      <DataState loading={loading} error={error} />
      {data && (
        <MessageThread
          messages={data.map((m) => ({ ...m, author: m.author?.fullName ?? legalCase.clientName, own: m.author !== null }))}
          closedNote={
            legalCase.status === "CLOSED" ? "Hồ sơ đã đóng." : legalCase.portalEnabled ? undefined : "Cổng khách hàng đang đóng."
          }
          onSend={async (content) => {
            await authorized(path, { method: "POST", body: { content } });
            reload();
          }}
        />
      )}
    </Card>
  );
}
