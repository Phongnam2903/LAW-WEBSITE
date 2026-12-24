import type { Metadata } from "next";
import { LoginSection } from "@/components/shared/LoginSection";

export const metadata: Metadata = {
  title: "Đăng nhập",
};

export default function LoginPage() {
  return <LoginSection />;
}
