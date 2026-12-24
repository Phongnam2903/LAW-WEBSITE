"use client";

import { useState, type SubmitEvent } from "react";
import Link from "next/link";
import { PaymentDetails } from "@/components/shared/PaymentDetails";
import { formatDay, formatMoney, INVOICE_STATUS_LABELS } from "@/components/admin/labels";
import { useUser } from "@/components/admin/session";
import { Badge, Button, Card, DataState, ErrorText, Field, inputClass, Modal, Pager, Select, Table } from "@/components/admin/ui";
import { queryString, useAction, useApi } from "@/components/admin/useApi";
import { authorized } from "@/services/auth";
import type { Invoice, InvoiceStatus } from "@/types/admin";
import type { Page } from "@/types/content";

function InvoiceForm({ caseId, invoice, onDone, onClose }: {
  caseId: string;
  invoice: Invoice | null;
  onDone: () => void;
  onClose: () => void;
}) {
  const { busy, error, run } = useAction();

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const body = {
      description: form.get("description"),
      amount: Number(form.get("amount")),
      dueDate: form.get("dueDate") || undefined,
    };
    const saved = await run(() =>
      invoice
        ? authorized(`/invoices/${invoice.id}`, { method: "PATCH", body })
        : authorized(`/cases/${caseId}/invoices`, { method: "POST", body })
    );
    if (saved) onDone();
  }

  return (
    <Modal title={invoice ? "Sửa phiếu thu phí" : "Lập phiếu thu phí"} onClose={onClose}>
      <form onSubmit={submit} className="space-y-4">
        <Field label="Nội dung"><input name="description" required maxLength={500} defaultValue={invoice?.description} className={inputClass} /></Field>
        <Field label="Số tiền (đồng)">
          <input name="amount" type="number" required min={1000} max={100_000_000_000} step={1} defaultValue={invoice?.amount} className={inputClass} />
        </Field>
        <Field label="Hạn thanh toán" hint="Phiếu được lưu ở dạng nháp. Khách chỉ nhận được sau khi bạn bấm Gửi khách.">
          <input name="dueDate" type="date" defaultValue={invoice?.dueDate ?? ""} className={inputClass} />
        </Field>
        <ErrorText>{error}</ErrorText>
        <div className="flex justify-end gap-2">
          <Button variant="secondary" onClick={onClose}>Hủy</Button>
          <Button type="submit" disabled={busy}>Lưu nháp</Button>
        </div>
      </form>
    </Modal>
  );
}

const CONFIRMATIONS: Partial<Record<InvoiceStatus, string>> = {
  SENT: "Gửi phiếu này cho khách? Sau khi gửi sẽ không sửa được nội dung.",
  PAID: "Xác nhận đã nhận đủ tiền của phiếu này?",
  VOID: "Hủy phiếu này?",
};

/** All invoices, or those of one case when `caseId` is given. */
export function Invoices({ caseId }: { caseId?: string }) {
  const canWrite = useUser().roleId !== "LAWYER";
  const [status, setStatus] = useState("");
  const [page, setPage] = useState(0);
  const [dialog, setDialog] = useState<{ edit: Invoice | null } | { pay: Invoice } | null>(null);
  const { data, error, loading, reload } = useApi<Page<Invoice>>(`/invoices${queryString({ caseId, status, page })}`);
  const action = useAction();
  const [today] = useState(() => new Date().toLocaleDateString("sv-SE", { timeZone: "Asia/Ho_Chi_Minh" }));

  async function change(invoice: Invoice, next: InvoiceStatus) {
    if (!window.confirm(CONFIRMATIONS[next])) return;
    if (await action.run(() => authorized(`/invoices/${invoice.id}`, { method: "PATCH", body: { status: next } }))) reload();
  }

  const list = (
    <>
      <ErrorText>{action.error}</ErrorText>
      <DataState loading={loading} error={error} empty={data?.items.length === 0 && "Chưa có phiếu thu phí"} />
      {data && data.items.length > 0 && (
        <>
          <Table head={["Mã", "Nội dung", "Số tiền", "Hạn", "Trạng thái", "Thao tác"]}>
            {data.items.map((invoice) => (
              <tr key={invoice.id}>
                <td className="whitespace-nowrap font-mono text-xs">{invoice.code}</td>
                <td>
                  {invoice.description}
                  {!caseId && (
                    <Link href={`/admin/cases/${invoice.caseId}`} className="block text-xs text-navy-700 underline">{invoice.clientName}</Link>
                  )}
                </td>
                <td className="whitespace-nowrap text-right tabular-nums">{formatMoney(invoice.amount)}</td>
                <td className="whitespace-nowrap">{invoice.dueDate && formatDay(invoice.dueDate)}</td>
                <td>
                  {invoice.status === "SENT" && invoice.dueDate && invoice.dueDate < today
                    ? <Badge tone="OVERDUE">Quá hạn</Badge>
                    : <Badge tone={invoice.status}>{INVOICE_STATUS_LABELS[invoice.status]}</Badge>}
                </td>
                <td>
                  <div className="flex flex-wrap gap-3 text-navy-700">
                    {invoice.payment && <button type="button" onClick={() => setDialog({ pay: invoice })} className="underline">Mã QR</button>}
                    {canWrite && invoice.status === "DRAFT" && (
                      <>
                        <button type="button" disabled={action.busy} onClick={() => change(invoice, "SENT")} className="underline">Gửi khách</button>
                        <button type="button" onClick={() => setDialog({ edit: invoice })} className="underline">Sửa</button>
                      </>
                    )}
                    {canWrite && invoice.status === "SENT" && (
                      <button type="button" disabled={action.busy} onClick={() => change(invoice, "PAID")} className="underline">Đã nhận tiền</button>
                    )}
                    {canWrite && (invoice.status === "DRAFT" || invoice.status === "SENT") && (
                      <button type="button" disabled={action.busy} onClick={() => change(invoice, "VOID")} className="underline">Hủy phiếu</button>
                    )}
                  </div>
                </td>
              </tr>
            ))}
          </Table>
          <Pager {...data} onPage={setPage} />
        </>
      )}
      {dialog && "edit" in dialog && caseIdOf(dialog.edit) && (
        <InvoiceForm
          caseId={caseIdOf(dialog.edit)!}
          invoice={dialog.edit}
          onClose={() => setDialog(null)}
          onDone={() => {
            setDialog(null);
            reload();
          }}
        />
      )}
      {dialog && "pay" in dialog && dialog.pay.payment && (
        <Modal title={`Thanh toán ${dialog.pay.code}`} onClose={() => setDialog(null)}>
          <PaymentDetails payment={dialog.pay.payment} amount={dialog.pay.amount} />
        </Modal>
      )}
    </>
  );

  function caseIdOf(invoice: Invoice | null): string | undefined {
    return invoice?.caseId ?? caseId;
  }

  if (caseId) {
    return (
      <Card title="Phí dịch vụ" actions={canWrite && <Button variant="secondary" onClick={() => setDialog({ edit: null })}>Lập phiếu</Button>}>
        {list}
      </Card>
    );
  }
  return (
    <>
      <div className="mb-4 w-52">
        <Select
          label="Trạng thái"
          value={status}
          onChange={(value) => {
            setStatus(value);
            setPage(0);
          }}
          options={INVOICE_STATUS_LABELS}
          empty="Mọi trạng thái"
        />
      </div>
      {list}
    </>
  );
}
