import type { Metadata } from "next";
import { PageHeader, Section } from "@/components/site/Section";

export const metadata: Metadata = {
  title: "Cổng khách hàng",
  robots: { index: false },
};

export default function PortalLayout({ children }: { children: React.ReactNode }) {
  return (
    <>
      <PageHeader title="Cổng khách hàng">Theo dõi hồ sơ, lịch hẹn, tài liệu và trao đổi với luật sư của bạn.</PageHeader>
      <Section>{children}</Section>
    </>
  );
}
