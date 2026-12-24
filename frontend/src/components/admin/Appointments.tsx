"use client";

import { useState, type SubmitEvent } from "react";
import Link from "next/link";
import {
  APPOINTMENT_STATUS_LABELS, APPOINTMENT_TARGETS, APPOINTMENT_TYPE_LABELS, formatDateTime,
} from "@/components/admin/labels";
import { Badge, Button, DataState, ErrorText, Field, inputClass, Modal, Pager, Select, Table } from "@/components/admin/ui";
import { queryString, useAction, useApi } from "@/components/admin/useApi";
import { toLocalInput } from "@/lib/local-input";
import { ApiError } from "@/services/api-client";
import { authorized } from "@/services/auth";
import type { Appointment, AppointmentStatus, AppointmentType } from "@/types/admin";
import type { Page } from "@/types/content";

type Target = { caseId: string } | { leadId: string };

const DURATIONS = { 15: "15 phút", 30: "30 phút", 45: "45 phút", 60: "1 giờ", 90: "1 giờ 30 phút", 120: "2 giờ", 180: "3 giờ", 240: "4 giờ", 480: "Cả ngày" };

/** Saves with `send`, asking first when the lawyer is already booked at that time. */
async function saveUnlessBusy(send: (allowOverlap: boolean) => Promise<unknown>): Promise<void> {
  try {
    await send(false);
  } catch (cause) {
    if (!(cause instanceof ApiError) || cause.code !== "schedule_conflict") throw cause;
    if (!window.confirm(`${cause.message}\n\nVẫn đặt lịch này?`)) throw cause;
    await send(true);
  }
}

export function AppointmentForm({ target, appointment, defaultType = "OFFLINE", onDone, onClose }: {
  /** Needed when creating. */
  target?: Target;
  appointment?: Appointment;
  defaultType?: AppointmentType;
  onDone: () => void;
  onClose: () => void;
}) {
  const [type, setType] = useState<string>(appointment?.appointmentType ?? defaultType);
  const [duration, setDuration] = useState(String(appointment?.durationMinutes ?? 60));
  const { busy, error, run } = useAction();

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const body = {
      ...target,
      appointmentType: type,
      scheduledAt: new Date(String(form.get("scheduledAt"))).toISOString(),
      durationMinutes: Number(duration),
      locationOrLink: form.get("locationOrLink"),
      notes: form.get("notes"),
    };
    const saved = await run(() =>
      saveUnlessBusy((allowOverlap) =>
        appointment
          ? authorized(`/appointments/${appointment.id}`, { method: "PATCH", body: { ...body, allowOverlap } })
          : authorized("/appointments", { method: "POST", body: { ...body, allowOverlap } })
      )
    );
    if (saved) onDone();
  }

  return (
    <Modal title={appointment ? "Sửa lịch hẹn" : "Tạo lịch hẹn"} onClose={onClose}>
      <form onSubmit={submit} className="space-y-4">
        <Field label="Hình thức">
          <Select value={type} onChange={setType} options={APPOINTMENT_TYPE_LABELS} />
        </Field>
        <Field label="Thời gian">
          <input
            type="datetime-local"
            name="scheduledAt"
            required
            defaultValue={appointment && toLocalInput(appointment.scheduledAt)}
            className={inputClass}
          />
        </Field>
        <Field label="Thời lượng">
          <Select value={duration} onChange={setDuration} options={{ [duration]: `${duration} phút`, ...DURATIONS }} />
        </Field>
        <Field label={type === "ONLINE" ? "Đường dẫn cuộc họp" : "Địa điểm"}>
          <input name="locationOrLink" maxLength={512} defaultValue={appointment?.locationOrLink ?? ""} className={inputClass} />
        </Field>
        <Field label="Ghi chú">
          <textarea name="notes" rows={3} maxLength={5000} defaultValue={appointment?.notes ?? ""} className={inputClass} />
        </Field>
        <ErrorText>{error}</ErrorText>
        <div className="flex justify-end gap-2">
          <Button variant="secondary" onClick={onClose}>Hủy</Button>
          <Button type="submit" disabled={busy}>Lưu</Button>
        </div>
      </form>
    </Modal>
  );
}

export function AppointmentList({ target, version = 0 }: {
  /** Limits the list to one lead or case. */
  target?: Target;
  /** Change it to load the list again. */
  version?: number;
}) {
  const [status, setStatus] = useState("");
  const [upcoming, setUpcoming] = useState(!target);
  const [page, setPage] = useState(0);
  // Fixed when the list opens: a moving "now" would reload it on every render.
  const [now] = useState(() => new Date().toISOString());
  const [editing, setEditing] = useState<Appointment | null>(null);
  const { data, error, loading, reload } = useApi<Page<Appointment>>(
    `/appointments${queryString({ ...target, status, page, from: upcoming ? now : undefined, v: version || undefined })}`
  );
  const action = useAction();

  async function changeStatus(id: string, next: AppointmentStatus) {
    if (next === "CANCELED" && !window.confirm("Hủy lịch hẹn này?")) return;
    if (await action.run(() => authorized(`/appointments/${id}`, { method: "PATCH", body: { status: next } }))) reload();
  }

  return (
    <div>
      {!target && (
        <div className="mb-4 flex flex-wrap items-center gap-4">
          <div className="w-52">
            <Select
              label="Lọc theo trạng thái"
              value={status}
              onChange={(value) => {
                setStatus(value);
                setPage(0);
              }}
              options={APPOINTMENT_STATUS_LABELS}
              empty="Mọi trạng thái"
            />
          </div>
          <label className="flex items-center gap-2 text-sm">
            <input
              type="checkbox"
              checked={upcoming}
              onChange={(e) => {
                setUpcoming(e.target.checked);
                setPage(0);
              }}
            />
            Chỉ lịch sắp tới
          </label>
        </div>
      )}
      <ErrorText>{action.error}</ErrorText>
      <DataState loading={loading} error={error} empty={data?.items.length === 0 && "Không có lịch hẹn"} />
      {data && data.items.length > 0 && (
        <>
          <Table head={["Thời gian", "Khách hàng", "Hình thức", "Trạng thái", "Thao tác"]}>
            {data.items.map((a) => (
              <tr key={a.id}>
                <td className="whitespace-nowrap">
                  {formatDateTime(a.scheduledAt)}
                  <span className="block text-xs text-charcoal-600">{a.durationMinutes} phút</span>
                </td>
                <td>
                  <Link
                    href={a.caseId ? `/admin/cases/${a.caseId}` : `/admin/leads/${a.leadId}`}
                    className="font-medium text-navy-900 hover:underline"
                  >
                    {a.clientName}
                  </Link>
                  <span className="block text-xs text-charcoal-600">{a.clientPhone}</span>
                  {a.attendees.length > 0 && (
                    <span className="block text-xs text-charcoal-600">Phụ trách: {a.attendees.map((u) => u.fullName).join(", ")}</span>
                  )}
                </td>
                <td>
                  {APPOINTMENT_TYPE_LABELS[a.appointmentType]}
                  <span className="block max-w-60 truncate text-xs text-charcoal-600">{a.locationOrLink}</span>
                </td>
                <td><Badge tone={a.status}>{APPOINTMENT_STATUS_LABELS[a.status]}</Badge></td>
                <td>
                  <div className="flex flex-wrap gap-3 text-navy-700">
                    {APPOINTMENT_TARGETS[a.status].map((next) => (
                      <button key={next} type="button" disabled={action.busy} onClick={() => changeStatus(a.id, next)} className="underline">
                        {{ CONFIRMED: "Xác nhận", COMPLETED: "Hoàn thành", CANCELED: "Hủy", PENDING: "" }[next]}
                      </button>
                    ))}
                    {APPOINTMENT_TARGETS[a.status].length > 0 && (
                      <button type="button" onClick={() => setEditing(a)} className="underline">Sửa</button>
                    )}
                  </div>
                </td>
              </tr>
            ))}
          </Table>
          <Pager {...data} onPage={setPage} />
        </>
      )}
      {editing && (
        <AppointmentForm
          appointment={editing}
          onClose={() => setEditing(null)}
          onDone={() => {
            setEditing(null);
            reload();
          }}
        />
      )}
    </div>
  );
}
