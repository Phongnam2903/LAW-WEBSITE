import type { Metadata } from "next";
import { ForgotPasswordSection } from "@/components/shared/ForgotPasswordSection";

export const metadata: Metadata = {
  title: "Quên mật khẩu",
  description:
    "Khôi phục mật khẩu tài khoản nhân sự bằng mã xác nhận gửi qua email.",
};

export default function ForgotPasswordPage() {
  return <ForgotPasswordSection />;
}
