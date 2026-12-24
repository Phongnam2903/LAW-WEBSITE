"use client";

import { useState } from "react";
import { LeadsPerDayChart } from "@/components/admin/LeadsPerDayChart";
import { formatMoney, LEAD_SOURCE_LABELS, LEAD_STATUS_LABELS } from "@/components/admin/labels";
import { Button, Card, DataState, ErrorText, Field, inputClass, PageTitle, Table } from "@/components/admin/ui";
import { useAction, useApi } from "@/components/admin/useApi";
import { practiceAreaLabel } from "@/lib/site";
import { downloadFile } from "@/services/auth";
import type { Report } from "@/types/admin";

const DAY_MS = 24 * 60 * 60_000;

function vietnamDate(time: number): string {
  return new Date(time).toLocaleDateString("sv-SE", { timeZone: "Asia/Ho_Chi_Minh" });
}

function Tile({ label, value }: { label: string; value: string | number }) {
  return (
    <div className="rounded-xl border border-neutral-300 bg-white p-5">
      <p className="text-sm text-charcoal-600">{label}</p>
      <p className="mt-1 text-2xl font-semibold text-navy-900">{value}</p>
    </div>
  );
}

/** One measure, so one color. Every bar carries its name and figure as text. */
function Bars({ title, counts, label }: { title: string; counts: Record<string, number>; label: (id: string) => string }) {
  const entries = Object.entries(counts).sort(([, a], [, b]) => b - a);
  const max = Math.max(1, ...entries.map(([, count]) => count));
  return (
    <Card title={title}>
      <DataState loading={false} empty={entries.length === 0 && "Chưa có dữ liệu"} />
      <ul className="space-y-3 text-sm">
        {entries.map(([id, count]) => (
          <li key={id}>
            <div className="mb-1 flex justify-between gap-3">
              <span>{label(id)}</span>
              <span className="font-medium tabular-nums">{count}</span>
            </div>
            <div className="h-2 rounded-r bg-info-600" style={{ width: `${(count / max) * 100}%` }} />
          </li>
        ))}
      </ul>
    </Card>
  );
}

export default function ReportsPage() {
  const [range, setRange] = useState(() => ({ from: vietnamDate(Date.now() - 29 * DAY_MS), to: vietnamDate(Date.now()) }));
  const query = `from=${range.from}&to=${range.to}`;
  const { data, error, loading } = useApi<Report>(range.from && range.to ? `/reports/summary?${query}` : null);
  const action = useAction();

  return (
    <>
      <PageTitle title="Báo cáo">
        <Button
          variant="secondary"
          disabled={action.busy || !data}
          onClick={() => action.run(() => downloadFile(`/reports/leads.csv?${query}`, `yeu-cau-tu-van_${range.from}_${range.to}.csv`))}
        >
          Xuất danh sách yêu cầu (Excel)
        </Button>
      </PageTitle>
      <div className="mb-5 grid max-w-md grid-cols-2 gap-3">
        <Field label="Từ ngày">
          <input type="date" value={range.from} max={range.to} onChange={(e) => setRange({ ...range, from: e.target.value })} className={inputClass} />
        </Field>
        <Field label="Đến ngày">
          <input type="date" value={range.to} min={range.from} onChange={(e) => setRange({ ...range, to: e.target.value })} className={inputClass} />
        </Field>
      </div>
      <ErrorText>{action.error}</ErrorText>
      <DataState loading={loading} error={error} />
      {data && (
        <div className="space-y-5">
          <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 xl:grid-cols-3">
            <Tile label="Yêu cầu tư vấn" value={data.leads} />
            <Tile
              label="Đã thành hồ sơ"
              value={data.leads === 0 ? "0" : `${data.convertedLeads} (${Math.round((data.convertedLeads / data.leads) * 100)}%)`}
            />
            <Tile label="Hồ sơ mở / đóng trong kỳ" value={`${data.casesOpened} / ${data.casesClosed}`} />
            <Tile label="Phí đã thu trong kỳ" value={formatMoney(data.paidAmount)} />
            <Tile label="Phí đang chờ thu (đến hôm nay)" value={formatMoney(data.outstandingAmount)} />
          </div>
          <Card title="Yêu cầu tư vấn theo thời gian"><LeadsPerDayChart days={data.leadsOverTime} /></Card>
          <div className="grid grid-cols-1 gap-5 xl:grid-cols-3">
            <Bars title="Theo trạng thái" counts={data.leadsByStatus} label={(id) => LEAD_STATUS_LABELS[id as keyof typeof LEAD_STATUS_LABELS]} />
            <Bars title="Theo nguồn" counts={data.leadsBySource} label={(id) => LEAD_SOURCE_LABELS[id as keyof typeof LEAD_SOURCE_LABELS]} />
            <Bars title="Theo lĩnh vực" counts={data.leadsByPracticeArea} label={practiceAreaLabel} />
          </div>
          {data.lawyers.length > 0 && (
            <div>
              <h2 className="mb-3 font-semibold text-navy-900">Khối lượng công việc của luật sư</h2>
              <Table head={["Luật sư", "Hồ sơ đang mở", "Hồ sơ đóng trong kỳ", "Yêu cầu nhận trong kỳ"]}>
                {data.lawyers.map((lawyer, i) => (
                  <tr key={i}>
                    <td>{lawyer.name}</td>
                    <td className="tabular-nums">{lawyer.openCases}</td>
                    <td className="tabular-nums">{lawyer.closedCases}</td>
                    <td className="tabular-nums">{lawyer.assignedLeads}</td>
                  </tr>
                ))}
              </Table>
            </div>
          )}
        </div>
      )}
    </>
  );
}
