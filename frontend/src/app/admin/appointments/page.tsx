import { AppointmentList } from "@/components/admin/Appointments";
import { PageTitle } from "@/components/admin/ui";

export default function AppointmentsPage() {
  return (
    <>
      <PageTitle title="Lịch hẹn">
        <p className="text-sm text-charcoal-600">Tạo lịch mới từ trang yêu cầu tư vấn hoặc hồ sơ.</p>
      </PageTitle>
      <AppointmentList />
    </>
  );
}
