"use client";

import { useState } from "react";
import Link from "next/link";
import { CASE_STATUS_LABELS, formatDateTime } from "@/components/admin/labels";
import { Badge, Button, DataState, inputClass, PageTitle, Pager, Select, Table } from "@/components/admin/ui";
import { queryString, useApi } from "@/components/admin/useApi";
import type { LegalCase } from "@/types/admin";
import type { Page } from "@/types/content";

export default function CasesPage() {
  const [filters, setFilters] = useState({ status: "", q: "" });
  const [page, setPage] = useState(0);
  const { data, error, loading } = useApi<Page<LegalCase>>(`/cases${queryString({ ...filters, page })}`);

  function filter(change: Partial<typeof filters>) {
    setFilters({ ...filters, ...change });
    setPage(0);
  }

  return (
    <>
      <PageTitle title="Hồ sơ vụ việc">
        <p className="text-sm text-charcoal-600">Hồ sơ mới được mở từ yêu cầu tư vấn đủ điều kiện.</p>
      </PageTitle>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          filter({ q: String(new FormData(e.currentTarget).get("q")) });
        }}
        className="mb-4 grid gap-3 sm:grid-cols-[1fr_auto_auto]"
      >
        <input name="q" type="search" aria-label="Tìm kiếm" placeholder="Tên hồ sơ, khách hàng hoặc mã yêu cầu" className={inputClass} />
        <Select label="Trạng thái" value={filters.status} onChange={(status) => filter({ status })} options={CASE_STATUS_LABELS} empty="Mọi trạng thái" />
        <Button type="submit" variant="secondary">Tìm</Button>
      </form>
      <DataState loading={loading} error={error} empty={data?.items.length === 0 && "Không có hồ sơ nào"} />
      {data && data.items.length > 0 && (
        <>
          <Table head={["Hồ sơ", "Khách hàng", "Trạng thái", "Luật sư", "Ngày mở"]}>
            {data.items.map((c) => (
              <tr key={c.id}>
                <td>
                  <Link href={`/admin/cases/${c.id}`} className="font-medium text-navy-900 hover:underline">{c.title}</Link>
                  <span className="block font-mono text-xs text-charcoal-600">{c.referenceCode}</span>
                </td>
                <td>{c.clientName}</td>
                <td><Badge tone={c.status}>{CASE_STATUS_LABELS[c.status]}</Badge></td>
                <td>{c.lawyers.map((l) => l.fullName).join(", ") || "Chưa phân công"}</td>
                <td className="whitespace-nowrap">{formatDateTime(c.openedAt)}</td>
              </tr>
            ))}
          </Table>
          <Pager {...data} onPage={setPage} />
        </>
      )}
    </>
  );
}
