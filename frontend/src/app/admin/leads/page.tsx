"use client";

import { useState, type SubmitEvent } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import {
  formatDateTime, LEAD_SOURCE_LABELS, LEAD_STATUS_LABELS, URGENCY_LABELS,
} from "@/components/admin/labels";
import { useUser } from "@/components/admin/session";
import {
  Badge, Button, DataState, ErrorText, Field, inputClass, Modal, PageTitle, Pager, Select, Table,
} from "@/components/admin/ui";
import { queryString, useAction, useApi } from "@/components/admin/useApi";
import { PRACTICE_AREAS, practiceAreaLabel } from "@/lib/site";
import { authorized } from "@/services/auth";
import type { Lead } from "@/types/admin";
import type { Page } from "@/types/content";

const AREA_OPTIONS = Object.fromEntries(PRACTICE_AREAS.map((a) => [a.id, a.label]));

function NewLeadForm({ onClose }: { onClose: () => void }) {
  const router = useRouter();
  const [source, setSource] = useState("HOTLINE");
  const [area, setArea] = useState("");
  const [urgency, setUrgency] = useState("NORMAL");
  const { busy, error, run } = useAction();

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const text = (name: string) => String(form.get(name)).trim() || null;
    await run(async () => {
      const lead = await authorized<Lead>("/leads/internal", {
        method: "POST",
        body: {
          fullName: text("fullName"), phone: text("phone"), email: text("email"),
          issueDescription: text("issueDescription"), practiceArea: area || null, source, urgency,
        },
      });
      router.push(`/admin/leads/${lead.id}`);
    });
  }

  return (
    <Modal title="Ghi nhận yêu cầu tư vấn" onClose={onClose}>
      <form onSubmit={submit} className="space-y-4">
        <Field label="Họ tên"><input name="fullName" required maxLength={255} className={inputClass} /></Field>
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="Điện thoại"><input name="phone" type="tel" required className={inputClass} /></Field>
          <Field label="Email"><input name="email" type="email" className={inputClass} /></Field>
          <Field label="Nguồn"><Select value={source} onChange={setSource} options={LEAD_SOURCE_LABELS} /></Field>
          <Field label="Mức độ"><Select value={urgency} onChange={setUrgency} options={URGENCY_LABELS} /></Field>
        </div>
        <Field label="Lĩnh vực"><Select value={area} onChange={setArea} options={AREA_OPTIONS} empty="Chưa rõ" /></Field>
        <Field label="Nội dung"><textarea name="issueDescription" required rows={4} maxLength={5000} className={inputClass} /></Field>
        <ErrorText>{error}</ErrorText>
        <div className="flex justify-end gap-2">
          <Button variant="secondary" onClick={onClose}>Hủy</Button>
          <Button type="submit" disabled={busy}>Lưu</Button>
        </div>
      </form>
    </Modal>
  );
}

export default function LeadsPage() {
  const user = useUser();
  const [filters, setFilters] = useState({ status: "", source: "", q: "" });
  const [page, setPage] = useState(0);
  const [creating, setCreating] = useState(false);
  const { data, error, loading } = useApi<Page<Lead>>(`/leads${queryString({ ...filters, page })}`);

  function filter(change: Partial<typeof filters>) {
    setFilters({ ...filters, ...change });
    setPage(0);
  }

  return (
    <>
      <PageTitle title="Yêu cầu tư vấn">
        {user.roleId !== "LAWYER" && <Button onClick={() => setCreating(true)}>Ghi nhận yêu cầu</Button>}
      </PageTitle>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          filter({ q: String(new FormData(e.currentTarget).get("q")) });
        }}
        className="mb-4 grid gap-3 sm:grid-cols-[1fr_auto_auto_auto]"
      >
        <input name="q" type="search" aria-label="Tìm kiếm" placeholder="Tên, điện thoại, email hoặc mã yêu cầu" className={inputClass} />
        <Select label="Trạng thái" value={filters.status} onChange={(status) => filter({ status })} options={LEAD_STATUS_LABELS} empty="Mọi trạng thái" />
        <Select label="Nguồn" value={filters.source} onChange={(source) => filter({ source })} options={LEAD_SOURCE_LABELS} empty="Mọi nguồn" />
        <Button type="submit" variant="secondary">Tìm</Button>
      </form>
      <DataState loading={loading} error={error} empty={data?.items.length === 0 && "Không có yêu cầu nào"} />
      {data && data.items.length > 0 && (
        <>
          <Table head={["Mã", "Khách hàng", "Lĩnh vực", "Mức độ", "Trạng thái", "Phụ trách", "Ngày gửi"]}>
            {data.items.map((lead) => (
              <tr key={lead.id}>
                <td className="whitespace-nowrap font-mono text-xs">{lead.referenceCode}</td>
                <td>
                  <Link href={`/admin/leads/${lead.id}`} className="font-medium text-navy-900 hover:underline">{lead.fullName}</Link>
                  <span className="block text-xs text-charcoal-600">{lead.phone ?? lead.email}</span>
                </td>
                <td>{practiceAreaLabel(lead.practiceArea)}</td>
                <td><Badge tone={lead.urgency}>{URGENCY_LABELS[lead.urgency]}</Badge></td>
                <td><Badge tone={lead.status}>{LEAD_STATUS_LABELS[lead.status]}</Badge></td>
                <td>{lead.assignedTo?.fullName ?? "Chưa phân công"}</td>
                <td className="whitespace-nowrap">{formatDateTime(lead.createdAt)}</td>
              </tr>
            ))}
          </Table>
          <Pager {...data} onPage={setPage} />
        </>
      )}
      {creating && <NewLeadForm onClose={() => setCreating(false)} />}
    </>
  );
}
