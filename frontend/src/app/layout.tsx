import type { Metadata } from "next";
import { Inter, Playfair_Display } from "next/font/google";
import "@/styles/globals.css";
import { SITE } from "@/lib/site";
import { ChatbotWidget } from "@/components/shared/ChatbotWidget";

const inter = Inter({
  variable: "--font-inter",
  subsets: ["latin", "vietnamese"],
});

const playfairDisplay = Playfair_Display({
  variable: "--font-playfair",
  subsets: ["latin", "vietnamese"],
});

export const metadata: Metadata = {
  metadataBase: new URL(SITE.url),
  title: {
    default: `${SITE.legalName} | Nền tảng pháp lý và trợ lý AI`,
    template: `%s | ${SITE.legalName}`,
  },
  description:
    "Công ty Luật Hợp danh Nghiệp Hưng - Đồng hành cùng cá nhân và doanh nghiệp với giải pháp pháp lý chuyên nghiệp, minh bạch và Trợ lý Pháp lý AI 24/7.",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html
      lang="vi"
      className={`${inter.variable} ${playfairDisplay.variable} h-full antialiased`}
    >
      <body className="min-h-full flex flex-col" suppressHydrationWarning>
        {children}
        <ChatbotWidget />
      </body>
    </html>
  );
}
