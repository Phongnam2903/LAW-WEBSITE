"use client";

import { useState } from "react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { AppointmentForm, AppointmentList } from "@/components/admin/Appointments";
import { Documents } from "@/components/admin/Documents";
import { Info } from "@/components/admin/Info";
import {
  APPOINTMENT_TYPE_LABELS, formatDateTime, LEAD_SOURCE_LABELS, LEAD_STATUS_LABELS, LEAD_TARGETS, URGENCY_LABELS,
} from "@/components/admin/labels";
import { useUser } from "@/components/admin/session";
import { Badge, Button, Card, DataState, ErrorText, inputClass, PageTitle, Select } from "@/components/admin/ui";
import { useAction, useApi } from "@/components/admin/useApi";
import { practiceAreaLabel } from "@/lib/site";
import { authorized } from "@/services/auth";
import type { LeadDetail, LeadStatus, LegalCase, UserSummary } from "@/types/admin";

export default function LeadPage() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  const canAssign = useUser().roleId !== "LAWYER";
  const { data, error, loading, reload } = useApi<LeadDetail>(`/leads/${id}`);
  const staff = useApi<UserSummary[]>(canAssign ? "/users/assignable" : null);
  const action = useAction();
  const [note, setNote] = useState("");
  const [scheduling, setScheduling] = useState(false);
  const [appointmentsVersion, setAppointmentsVersion] = useState(0);

  if (!data) return <DataState loading={loading} error={error} />;
  const { lead } = data;

  async function update(body: Record<string, unknown>) {
    if (await action.run(() => authorized(`/leads/${id}`, { method: "PATCH", body }))) reload();
  }

  async function changeStatus(status: LeadStatus) {
    if (status !== "LOST") return update({ status });
    const lostReason = window.prompt("Lý do không tiếp tục:")?.trim();
    if (lostReason) await update({ status, lostReason });
  }

  async function addNote() {
    if (await action.run(() => authorized(`/leads/${id}/notes`, { method: "POST", body: { content: note } }))) {
      setNote("");
      reload();
    }
  }

  async function openCase() {
    await action.run(async () => {
      const legalCase = await authorized<LegalCase>("/cases", { method: "POST", body: { leadId: id } });
      router.push(`/admin/cases/${legalCase.id}`);
    });
  }

  const closed = lead.status === "LOST" || lead.status === "CONVERTED";
  return (
    <>
      <PageTitle title={lead.fullName}>
        <Badge tone={lead.status}>{LEAD_STATUS_LABELS[lead.status]}</Badge>
        {LEAD_TARGETS[lead.status].map((status) => (
          <Button
            key={status}
            variant={status === "LOST" ? "danger" : "secondary"}
            disabled={action.busy}
            onClick={() => changeStatus(status)}
          >
            {LEAD_STATUS_LABELS[status]}
          </Button>
        ))}
        {canAssign && lead.status === "QUALIFIED" && (
          <Button disabled={action.busy} onClick={openCase}>Mở hồ sơ vụ việc</Button>
        )}
        {data.caseId && (
          <Link href={`/admin/cases/${data.caseId}`} className="rounded-lg bg-navy-900 px-4 py-2 text-sm font-medium text-white">
            Xem hồ sơ
          </Link>
        )}
      </PageTitle>
      <div className="mb-4"><ErrorText>{action.error}</ErrorText></div>
      {data.possibleDuplicates.length > 0 && (
        <div className="mb-5 rounded-xl border border-warning-600 bg-white p-4 text-sm">
          Có thể trùng với:{" "}
          {data.possibleDuplicates.map((d) => (
            <Link key={d.id} href={`/admin/leads/${d.id}`} className="mr-3 text-navy-700 underline">
              {d.referenceCode} ({LEAD_STATUS_LABELS[d.status]}, {formatDateTime(d.createdAt)})
            </Link>
          ))}
        </div>
      )}
      <div className="grid gap-5 xl:grid-cols-[2fr_1fr]">
        <div className="space-y-5">
          <Card title="Thông tin yêu cầu">
            <Info
              items={[
                ["Mã yêu cầu", lead.referenceCode],
                ["Nguồn", LEAD_SOURCE_LABELS[lead.source]],
                ["Điện thoại", lead.phone && <a href={`tel:${lead.phone}`} className="underline">{lead.phone}</a>],
                ["Email", lead.email && <a href={`mailto:${lead.email}`} className="underline">{lead.email}</a>],
                ["Lĩnh vực", practiceAreaLabel(lead.practiceArea)],
                ["Mức độ", <Badge key="u" tone={lead.urgency}>{URGENCY_LABELS[lead.urgency]}</Badge>],
                ["Hình thức mong muốn", lead.preferredType && APPOINTMENT_TYPE_LABELS[lead.preferredType]],
                ["Thời gian mong muốn", lead.preferredTime],
                ["Ngày gửi", formatDateTime(lead.createdAt)],
                ["Đồng ý chính sách bảo mật", lead.consentAt && formatDateTime(lead.consentAt)],
                ...(lead.lostReason ? [["Lý do không tiếp tục", lead.lostReason] as [string, string]] : []),
              ]}
            />
            <h3 className="mb-1 mt-5 text-xs text-charcoal-600">Nội dung</h3>
            <p className="whitespace-pre-wrap text-sm leading-relaxed">{lead.issueDescription}</p>
          </Card>
          <Card
            title="Lịch hẹn"
            actions={!closed && <Button variant="secondary" onClick={() => setScheduling(true)}>Tạo lịch hẹn</Button>}
          >
            <AppointmentList target={{ leadId: id }} version={appointmentsVersion} />
          </Card>
          <Documents target={{ leadId: id }} />
        </div>
        <div className="space-y-5">
          <Card title="Phụ trách">
            {canAssign && staff.data ? (
              <Select
                label="Người phụ trách"
                value={lead.assignedTo?.id ?? ""}
                onChange={(assignedTo) => update({ assignedTo })}
                options={Object.fromEntries(staff.data.map((u) => [u.id, u.fullName]))}
                empty="Chưa phân công"
              />
            ) : (
              <p className="text-sm">{lead.assignedTo?.fullName ?? "Chưa phân công"}</p>
            )}
          </Card>
          <Card title="Ghi chú nội bộ">
            <textarea
              aria-label="Ghi chú mới"
              rows={3}
              maxLength={5000}
              value={note}
              onChange={(e) => setNote(e.target.value)}
              className={inputClass}
            />
            <Button className="mt-2" disabled={!note.trim() || action.busy} onClick={addNote}>Thêm ghi chú</Button>
            <ul className="mt-4 space-y-4 text-sm">
              {data.notes.map((n) => (
                <li key={n.id} className="border-l-2 border-neutral-300 pl-3">
                  <p className="whitespace-pre-wrap">{n.content}</p>
                  <p className="mt-1 text-xs text-charcoal-600">{n.author.fullName}, {formatDateTime(n.createdAt)}</p>
                </li>
              ))}
            </ul>
          </Card>
        </div>
      </div>
      {scheduling && (
        <AppointmentForm
          target={{ leadId: id }}
          defaultType={lead.preferredType ?? undefined}
          onClose={() => setScheduling(false)}
          onDone={() => {
            setScheduling(false);
            setAppointmentsVersion(appointmentsVersion + 1);
          }}
        />
      )}
    </>
  );
}
