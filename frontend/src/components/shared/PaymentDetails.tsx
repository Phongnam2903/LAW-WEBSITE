import { QRCodeSVG } from "qrcode.react";
import { formatMoney } from "@/components/admin/labels";
import type { Invoice } from "@/types/admin";

/** The code is a VietQR transfer request: any Vietnamese banking app fills in the account, amount and note from it. */
export function PaymentDetails({ payment, amount }: { payment: NonNullable<Invoice["payment"]>; amount: number }) {
  return (
    <div className="flex flex-wrap items-center gap-6">
      <QRCodeSVG value={payment.qr} size={176} marginSize={2} title={`Mã QR chuyển khoản ${formatMoney(amount)}`} className="rounded-lg border border-neutral-300" />
      <dl className="space-y-2 text-sm">
        {[
          ["Ngân hàng", payment.bankName],
          ["Số tài khoản", payment.accountNumber],
          ["Chủ tài khoản", payment.accountName],
          ["Số tiền", formatMoney(amount)],
          ["Nội dung chuyển khoản", payment.note],
        ].map(([label, value]) => (
          <div key={label}>
            <dt className="text-xs text-charcoal-600">{label}</dt>
            <dd className="font-medium text-navy-900">{value}</dd>
          </div>
        ))}
      </dl>
    </div>
  );
}
