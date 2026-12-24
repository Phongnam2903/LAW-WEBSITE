"use client";

import { useState, type SubmitEvent } from "react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { AppointmentForm, AppointmentList } from "@/components/admin/Appointments";
import { CaseMessages, PortalAccess } from "@/components/admin/ClientPortal";
import { Documents } from "@/components/admin/Documents";
import { Info } from "@/components/admin/Info";
import {
  ACTIVITY_LABELS, activityText, CASE_STATUS_LABELS, CASE_TARGETS, formatDateTime, MANUAL_ACTIVITIES,
} from "@/components/admin/labels";
import { Invoices } from "@/components/admin/Invoices";
import { useUser } from "@/components/admin/session";
import { CaseTasks } from "@/components/admin/Tasks";
import { Badge, Button, Card, DataState, ErrorText, Field, inputClass, Modal, PageTitle, Select } from "@/components/admin/ui";
import { useAction, useApi } from "@/components/admin/useApi";
import { authorized } from "@/services/auth";
import type { CaseDetail, CaseStatus, UserSummary } from "@/types/admin";

export default function CasePage() {
  const { id } = useParams<{ id: string }>();
  const user = useUser();
  const canAssign = user.roleId !== "LAWYER";
  const { data, error, loading, reload } = useApi<CaseDetail>(`/cases/${id}`);
  const staff = useApi<UserSummary[]>(canAssign ? "/users/assignable" : null);
  const action = useAction();
  const [activity, setActivity] = useState({ type: "NOTE", details: "" });
  const [dialog, setDialog] = useState<"edit" | "schedule" | null>(null);
  const [appointmentsVersion, setAppointmentsVersion] = useState(0);

  if (!data) return <DataState loading={loading} error={error} />;
  const { legalCase, lead, activities } = data;
  const closed = legalCase.status === "CLOSED";
  const targets = closed && user.roleId !== "SUPER_ADMIN" ? [] : CASE_TARGETS[legalCase.status];

  async function update(body: Record<string, unknown>) {
    const saved = await action.run(() => authorized(`/cases/${id}`, { method: "PATCH", body }));
    if (saved) reload();
    return saved;
  }

  async function changeStatus(status: CaseStatus) {
    if (status === "CLOSED" && !window.confirm("Đóng hồ sơ này? Chỉ quản trị viên mới mở lại được.")) return;
    await update({ status });
  }

  async function addActivity() {
    if (await action.run(() => authorized(`/cases/${id}/activities`, { method: "POST", body: activity }))) {
      setActivity({ ...activity, details: "" });
      reload();
    }
  }

  async function saveDetails(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    if (await update({ title: form.get("title"), description: form.get("description") })) setDialog(null);
  }

  const assigned = legalCase.lawyers.map((l) => l.id);
  return (
    <>
      <PageTitle title={legalCase.title}>
        <Badge tone={legalCase.status}>{CASE_STATUS_LABELS[legalCase.status]}</Badge>
        {targets.map((status) => (
          <Button
            key={status}
            variant={status === "CLOSED" ? "danger" : "secondary"}
            disabled={action.busy}
            onClick={() => changeStatus(status)}
          >
            {status === "CLOSED" ? "Đóng hồ sơ" : closed ? "Mở lại" : CASE_STATUS_LABELS[status]}
          </Button>
        ))}
        <Button variant="secondary" onClick={() => setDialog("edit")}>Sửa</Button>
      </PageTitle>
      <div className="mb-4"><ErrorText>{action.error}</ErrorText></div>
      <div className="grid grid-cols-1 gap-5 xl:grid-cols-[minmax(0,2fr)_minmax(0,1fr)]">
        <div className="space-y-5">
          <Card title="Thông tin hồ sơ">
            <Info
              items={[
                ["Khách hàng", lead.fullName],
                ["Điện thoại", lead.phone],
                ["Email", lead.email],
                ["Mã yêu cầu", canAssign || lead.assignedTo?.id === user.id
                  ? <Link key="l" href={`/admin/leads/${lead.id}`} className="underline">{lead.referenceCode}</Link>
                  : lead.referenceCode],
                ["Ngày mở", formatDateTime(legalCase.openedAt)],
                ["Ngày đóng", legalCase.closedAt && formatDateTime(legalCase.closedAt)],
              ]}
            />
            <h3 className="mb-1 mt-5 text-xs text-charcoal-600">Mô tả</h3>
            <p className="whitespace-pre-wrap text-sm leading-relaxed">{legalCase.description}</p>
          </Card>
          <CaseTasks
            caseId={id}
            readOnly={closed}
            assignees={canAssign ? [...legalCase.lawyers, ...(staff.data ?? []).filter((u) => u.roleId !== "LAWYER")] : legalCase.lawyers}
          />
          <Card title="Lịch hẹn" actions={!closed && <Button variant="secondary" onClick={() => setDialog("schedule")}>Tạo lịch hẹn</Button>}>
            <AppointmentList target={{ caseId: id }} version={appointmentsVersion} />
          </Card>
          <Documents target={{ caseId: id }} onChange={reload} />
          <Invoices caseId={id} />
          <CaseMessages legalCase={legalCase} />
        </div>
        <div className="space-y-5">
          <Card title="Luật sư phụ trách">
            {canAssign && staff.data ? (
              <fieldset disabled={action.busy} className="space-y-2 text-sm">
                <legend className="sr-only">Chọn luật sư phụ trách</legend>
                {staff.data.filter((u) => u.roleId === "LAWYER").map((u) => (
                  <label key={u.id} className="flex items-center gap-2">
                    <input
                      type="checkbox"
                      checked={assigned.includes(u.id)}
                      onChange={(e) =>
                        update({ lawyerIds: e.target.checked ? [...assigned, u.id] : assigned.filter((x) => x !== u.id) })
                      }
                    />
                    {u.fullName}
                  </label>
                ))}
              </fieldset>
            ) : (
              <p className="text-sm">{legalCase.lawyers.map((l) => l.fullName).join(", ") || "Chưa phân công"}</p>
            )}
          </Card>
          <PortalAccess legalCase={legalCase} lead={lead} onChange={reload} />
          <Card title="Nhật ký hồ sơ">
            {!closed && (
              <div className="mb-5 space-y-2">
                <Select
                  label="Loại hoạt động"
                  value={activity.type}
                  onChange={(type) => setActivity({ ...activity, type })}
                  options={Object.fromEntries(MANUAL_ACTIVITIES.map((t) => [t, ACTIVITY_LABELS[t]]))}
                />
                <textarea
                  aria-label="Nội dung hoạt động"
                  rows={3}
                  maxLength={10000}
                  value={activity.details}
                  onChange={(e) => setActivity({ ...activity, details: e.target.value })}
                  className={inputClass}
                />
                <Button disabled={!activity.details.trim() || action.busy} onClick={addActivity}>Ghi nhận</Button>
              </div>
            )}
            <ul className="space-y-4 text-sm">
              {activities.map((a) => (
                <li key={a.id} className="border-l-2 border-neutral-300 pl-3">
                  <p className="text-xs font-semibold text-navy-900">{ACTIVITY_LABELS[a.type] ?? a.type}</p>
                  <p className="whitespace-pre-wrap">{activityText(a.type, a.details)}</p>
                  <p className="mt-1 text-xs text-charcoal-600">{a.author.fullName}, {formatDateTime(a.createdAt)}</p>
                </li>
              ))}
            </ul>
          </Card>
        </div>
      </div>
      {dialog === "edit" && (
        <Modal title="Sửa hồ sơ" onClose={() => setDialog(null)}>
          <form onSubmit={saveDetails} className="space-y-4">
            <Field label="Tên hồ sơ"><input name="title" required maxLength={255} defaultValue={legalCase.title} className={inputClass} /></Field>
            <Field label="Mô tả"><textarea name="description" rows={6} maxLength={10000} defaultValue={legalCase.description ?? ""} className={inputClass} /></Field>
            <ErrorText>{action.error}</ErrorText>
            <Button type="submit" disabled={action.busy}>Lưu</Button>
          </form>
        </Modal>
      )}
      {dialog === "schedule" && (
        <AppointmentForm
          target={{ caseId: id }}
          onClose={() => setDialog(null)}
          onDone={() => {
            setDialog(null);
            setAppointmentsVersion(appointmentsVersion + 1);
          }}
        />
      )}
    </>
  );
}
