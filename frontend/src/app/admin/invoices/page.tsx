import { Invoices } from "@/components/admin/Invoices";
import { PageTitle } from "@/components/admin/ui";

export default function InvoicesPage() {
  return (
    <>
      <PageTitle title="Phí dịch vụ">
        <p className="text-sm text-charcoal-600">Lập phiếu mới từ trang hồ sơ.</p>
      </PageTitle>
      <Invoices />
    </>
  );
}
