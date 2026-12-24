import type { Metadata } from "next";
import { ConsultationSection } from "@/components/shared/ConsultationSection";

export const metadata: Metadata = {
  title: "Đặt Lịch Tư Vấn Pháp Lý",
  description:
    "Đăng ký tư vấn pháp lý trực tiếp hoặc trực tuyến cùng đội ngũ luật sư giàu kinh nghiệm của Công ty Luật Hợp danh Nghiệp Hưng.",
};

export default function ConsultationPage() {
  return <ConsultationSection />;
}
