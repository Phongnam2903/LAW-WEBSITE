"use client";

import { useState } from "react";
import { AppointmentCalendar } from "@/components/admin/AppointmentCalendar";
import { AppointmentList } from "@/components/admin/Appointments";
import { Button, PageTitle } from "@/components/admin/ui";

export default function AppointmentsPage() {
  const [view, setView] = useState<"month" | "list">("month");
  return (
    <>
      <PageTitle title="Lịch hẹn">
        <p className="mr-2 text-sm text-charcoal-600">Tạo lịch mới từ trang yêu cầu tư vấn hoặc hồ sơ.</p>
        <Button variant={view === "month" ? "primary" : "secondary"} aria-pressed={view === "month"} onClick={() => setView("month")}>Lịch tháng</Button>
        <Button variant={view === "list" ? "primary" : "secondary"} aria-pressed={view === "list"} onClick={() => setView("list")}>Danh sách</Button>
      </PageTitle>
      {view === "month" ? <AppointmentCalendar /> : <AppointmentList />}
    </>
  );
}
