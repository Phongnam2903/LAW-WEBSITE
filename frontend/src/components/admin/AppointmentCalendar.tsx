"use client";

import { useMemo, useState } from "react";
import Link from "next/link";
import { ChevronLeft, ChevronRight } from "lucide-react";
import { APPOINTMENT_STATUS_LABELS, APPOINTMENT_TYPE_LABELS, TASK_KIND_LABELS } from "@/components/admin/labels";
import { TASK_TONES } from "@/components/admin/Tasks";
import { Button, DataState } from "@/components/admin/ui";
import { queryString, useApi } from "@/components/admin/useApi";
import { cn } from "@/lib/cn";
import type { Appointment, CaseTask } from "@/types/admin";
import type { Page } from "@/types/content";

const WEEKDAYS = ["T2", "T3", "T4", "T5", "T6", "T7", "CN"];
const PAGE_SIZE = 100;

interface Entry {
  id: string;
  at: string;
  text: string;
  detail: string;
  href: string;
  tone: string;
}

const dayKey = (date: Date) => date.toLocaleDateString("sv-SE");

/** Whole weeks, Monday first, that cover the month. */
function daysOf(month: Date): Date[] {
  const offset = (month.getDay() + 6) % 7;
  const lastDay = new Date(month.getFullYear(), month.getMonth() + 1, 0).getDate();
  const cells = Math.ceil((offset + lastDay) / 7) * 7;
  return Array.from({ length: cells }, (_, i) => new Date(month.getFullYear(), month.getMonth(), 1 - offset + i));
}

export function AppointmentCalendar() {
  const [today] = useState(() => new Date());
  const [month, setMonth] = useState(() => new Date(today.getFullYear(), today.getMonth(), 1));
  const days = useMemo(() => daysOf(month), [month]);
  const end = new Date(days.at(-1)!);
  end.setDate(end.getDate() + 1);
  const range = { from: days[0].toISOString(), to: end.toISOString(), size: PAGE_SIZE };
  const appointments = useApi<Page<Appointment>>(`/appointments${queryString(range)}`);
  const tasks = useApi<Page<CaseTask>>(`/tasks${queryString({ ...range, open: "true" })}`);

  const entries: Entry[] = [
    ...(appointments.data?.items ?? []).filter((a) => a.status !== "CANCELED").map((a) => ({
      id: a.id,
      at: a.scheduledAt,
      text: a.clientName,
      detail: `${APPOINTMENT_TYPE_LABELS[a.appointmentType]}, ${a.durationMinutes} phút, ${APPOINTMENT_STATUS_LABELS[a.status].toLowerCase()}`,
      href: a.caseId ? `/admin/cases/${a.caseId}` : `/admin/leads/${a.leadId}`,
      tone: "bg-info-600/10 text-info-600",
    })),
    ...(tasks.data?.items ?? []).map((t) => ({
      id: t.id,
      at: t.dueAt,
      text: t.title,
      detail: `${TASK_KIND_LABELS[t.kind]}, ${t.caseTitle}`,
      href: `/admin/cases/${t.caseId}`,
      tone: TASK_TONES[t.kind],
    })),
  ].sort((a, b) => a.at.localeCompare(b.at));
  const isCut = [appointments.data, tasks.data].some((page) => page && page.total > PAGE_SIZE);

  function move(step: number) {
    setMonth(new Date(month.getFullYear(), month.getMonth() + step, 1));
  }

  const entryLink = (entry: Entry) => (
    <Link
      key={entry.id}
      href={entry.href}
      title={`${entry.text} (${entry.detail})`}
      className={cn("block truncate rounded px-1.5 py-0.5 text-xs hover:underline", entry.tone)}
    >
      {new Date(entry.at).toLocaleTimeString("vi-VN", { hour: "2-digit", minute: "2-digit" })} {entry.text}
    </Link>
  );

  return (
    <div>
      <div className="mb-4 flex flex-wrap items-center gap-2">
        <Button variant="secondary" onClick={() => move(-1)} aria-label="Tháng trước"><ChevronLeft className="h-4 w-4" /></Button>
        <h2 aria-live="polite" className="w-36 text-center font-semibold text-navy-900">Tháng {month.getMonth() + 1}/{month.getFullYear()}</h2>
        <Button variant="secondary" onClick={() => move(1)} aria-label="Tháng sau"><ChevronRight className="h-4 w-4" /></Button>
        <Button variant="secondary" onClick={() => setMonth(new Date(today.getFullYear(), today.getMonth(), 1))}>Hôm nay</Button>
        <ul className="ml-auto flex flex-wrap gap-2 text-xs">
          <li className="rounded bg-info-600/10 px-2 py-1 text-info-600">Lịch hẹn</li>
          <li className={cn("rounded px-2 py-1", TASK_TONES.DEADLINE)}>Thời hạn tố tụng</li>
          <li className={cn("rounded px-2 py-1", TASK_TONES.HEARING)}>Phiên tòa, hòa giải</li>
          <li className={cn("rounded border border-neutral-300 px-2 py-1", TASK_TONES.TASK)}>Việc cần làm</li>
        </ul>
      </div>
      <DataState loading={appointments.loading || tasks.loading} error={appointments.error ?? tasks.error} />
      {isCut && <p className="mb-2 text-sm text-warning-600">Tháng này có quá nhiều mục, lịch chỉ hiện {PAGE_SIZE} mục đầu mỗi loại.</p>}

      <div className="hidden overflow-hidden rounded-xl border border-neutral-300 bg-white md:block">
        <div className="grid grid-cols-7 border-b border-neutral-300 bg-neutral-100 text-center text-xs font-medium text-charcoal-600">
          {WEEKDAYS.map((day) => <span key={day} className="py-2">{day}</span>)}
        </div>
        <div className="grid grid-cols-7 gap-px bg-neutral-300">
          {days.map((day) => {
            const key = dayKey(day);
            return (
              <div key={key} className={cn("min-h-28 space-y-1 bg-white p-1.5", day.getMonth() !== month.getMonth() && "bg-neutral-100")}>
                <span className={cn("inline-flex h-6 min-w-6 items-center justify-center text-xs", key === dayKey(today) ? "rounded-full bg-navy-900 text-white" : "text-charcoal-600")}>
                  {day.getDate()}
                </span>
                {entries.filter((e) => dayKey(new Date(e.at)) === key).map(entryLink)}
              </div>
            );
          })}
        </div>
      </div>
      {/* A month grid does not fit a phone, so small screens list the days that have something on. */}
      <ul className="space-y-3 md:hidden">
        {days.map((day) => {
          const ofDay = entries.filter((e) => dayKey(new Date(e.at)) === dayKey(day));
          return ofDay.length > 0 && (
            <li key={dayKey(day)} className="rounded-xl border border-neutral-300 bg-white p-3">
              <p className="mb-2 text-xs font-semibold text-navy-900">{day.toLocaleDateString("vi-VN", { weekday: "long", day: "numeric", month: "numeric" })}</p>
              <div className="space-y-1">{ofDay.map(entryLink)}</div>
            </li>
          );
        })}
      </ul>
    </div>
  );
}
