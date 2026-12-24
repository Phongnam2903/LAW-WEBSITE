"use client";

import Link from "next/link";
import { LeadsPerDayChart } from "@/components/admin/LeadsPerDayChart";
import {
  APPOINTMENT_STATUS_LABELS, APPOINTMENT_TYPE_LABELS, CASE_STATUS_LABELS, formatDateTime, LEAD_SOURCE_LABELS,
  LEAD_STATUS_LABELS,
} from "@/components/admin/labels";
import { useUser } from "@/components/admin/session";
import { TaskItems } from "@/components/admin/Tasks";
import { Card, DataState, PageTitle } from "@/components/admin/ui";
import { useApi } from "@/components/admin/useApi";
import type { CaseTask, Dashboard } from "@/types/admin";
import type { Page } from "@/types/content";

function Tile({ label, value, href }: { label: string; value: number; href: string }) {
  return (
    <Link href={href} className="rounded-xl border border-neutral-300 bg-white p-5 hover:shadow-md">
      <span className="text-sm text-charcoal-600">{label}</span>
      <span className="mt-1 block text-3xl font-semibold text-navy-900">{value}</span>
    </Link>
  );
}

function Counts({ title, counts, labels }: {
  title: string;
  counts: Record<string, number>;
  labels: Record<string, string>;
}) {
  return (
    <Card title={title}>
      <dl className="space-y-2 text-sm">
        {Object.entries(labels).map(([id, label]) => (
          <div key={id} className="flex justify-between">
            <dt className="text-charcoal-600">{label}</dt>
            <dd className="font-medium tabular-nums">{counts[id] ?? 0}</dd>
          </div>
        ))}
      </dl>
    </Card>
  );
}

export default function DashboardPage() {
  const user = useUser();
  const isEditor = user.roleId === "CONTENT_CREATOR";
  const { data, error, loading } = useApi<Dashboard>(isEditor ? null : "/dashboard");
  const tasks = useApi<Page<CaseTask>>(isEditor ? null : "/tasks?mine=true&open=true&size=6");

  if (isEditor) {
    return (
      <>
        <PageTitle title={`Xin chào, ${user.fullName}`} />
        <Card>Chọn mục nội dung ở thanh bên để bắt đầu biên tập.</Card>
      </>
    );
  }
  if (!data) return <DataState loading={loading} error={error} />;

  return (
    <>
      <PageTitle title={`Xin chào, ${user.fullName}`} />
      <div className="space-y-5">
        <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 xl:grid-cols-4">
          <Tile label="Yêu cầu mới" value={data.leadsByStatus.NEW ?? 0} href="/admin/leads" />
          <Tile label="Yêu cầu đủ điều kiện" value={data.leadsByStatus.QUALIFIED ?? 0} href="/admin/leads" />
          <Tile label="Lịch hẹn chờ xác nhận" value={data.appointmentsByStatus.PENDING ?? 0} href="/admin/appointments" />
          <Tile label="Hồ sơ đang xử lý" value={data.casesByStatus.IN_PROGRESS ?? 0} href="/admin/cases" />
        </div>
        <div className="grid grid-cols-1 gap-5 xl:grid-cols-2">
          <Card title="Yêu cầu tư vấn trong 14 ngày qua">
            <LeadsPerDayChart days={data.leadsPerDay} />
          </Card>
          <Card title="Lịch hẹn sắp tới">
            <DataState loading={false} empty={data.upcomingAppointments.length === 0 && "Không có lịch hẹn sắp tới"} />
            <ul className="divide-y divide-neutral-300 text-sm">
              {data.upcomingAppointments.map((a) => (
                <li key={a.id} className="flex justify-between gap-4 py-2.5">
                  <Link href={a.caseId ? `/admin/cases/${a.caseId}` : `/admin/leads/${a.leadId}`} className="hover:underline">
                    <span className="font-medium text-navy-900">{a.clientName}</span>
                    <span className="block text-charcoal-600">
                      {APPOINTMENT_TYPE_LABELS[a.appointmentType]}, {APPOINTMENT_STATUS_LABELS[a.status].toLowerCase()}
                    </span>
                  </Link>
                  <span className="whitespace-nowrap">{formatDateTime(a.scheduledAt)}</span>
                </li>
              ))}
            </ul>
          </Card>
        </div>
        <Card title="Việc của tôi sắp đến hạn" actions={<Link href="/admin/tasks" className="text-sm text-navy-700 underline">Xem tất cả</Link>}>
          <DataState loading={tasks.loading} error={tasks.error} empty={tasks.data?.items.length === 0 && "Không có việc nào"} />
          {tasks.data && <TaskItems tasks={tasks.data.items} showCase />}
        </Card>
        <div className="grid grid-cols-1 gap-5 md:grid-cols-3">
          <Counts title="Yêu cầu theo trạng thái" counts={data.leadsByStatus} labels={LEAD_STATUS_LABELS} />
          <Counts title="Yêu cầu theo nguồn" counts={data.leadsBySource} labels={LEAD_SOURCE_LABELS} />
          <Counts title="Hồ sơ theo trạng thái" counts={data.casesByStatus} labels={CASE_STATUS_LABELS} />
        </div>
      </div>
    </>
  );
}
