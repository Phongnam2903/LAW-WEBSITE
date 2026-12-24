import { CHAT_DISCLAIMER } from "@/lib/chat-prompts";
import type { ConsultationPrefill } from "@/lib/consultation-prefill";
import { vietnamDay } from "@/lib/date";
import { SITE } from "@/lib/site";
import type { ChatSession } from "@/types/chat";

/** Which practice area a cited law belongs to. */
const AREA_BY_LAW: [RegExp, string][] = [
  [/đất đai/i, "real_estate"],
  [/doanh nghiệp/i, "corporate"],
  [/lao động/i, "labor"],
  [/hôn nhân/i, "family"],
  [/dân sự/i, "dispute"],
];

const MAX_DESCRIPTION = 4500;

function plainText(markdown: string): string {
  return markdown.replace(/\*\*|`/g, "").replace(/^#+\s*/gm, "").replace(/\[(.+?)\]\(.+?\)/g, "$1").trim();
}

/** "Luật > Chương > Mục > Điều" shortened to the law and the article. */
function shortCitation(breadcrumb: string): string {
  const parts = breadcrumb.split(" > ");
  return parts.length > 1 ? `${parts[0]}, ${parts.at(-1)}` : breadcrumb;
}

/** The "Kết luận" part of a four-part answer, or the whole answer when it has no parts. */
function conclusionOf(answer: string): string {
  const [, firstPart] = answer.split(/^### .*$/m);
  return plainText(firstPart ?? answer);
}

export function toPrefill(session: ChatSession): ConsultationPrefill {
  const answers = session.messages.filter((m) => m.sender === "bot" && !m.failed);
  const last = answers.at(-1);
  const citations = answers.flatMap((m) => m.citations ?? []);
  const area = AREA_BY_LAW.find(([law]) => law.test(last?.citations?.[0] ?? citations[0] ?? ""));
  const questions = session.messages.filter((m) => m.sender === "user").map((m) => `- ${m.text}`);

  const parts = [`Câu hỏi của tôi:\n${questions.join("\n")}`];
  if (last) parts.push(`Tóm tắt trả lời của trợ lý AI (tham khảo):\n${conclusionOf(last.text)}`);
  if (last?.citations?.length) parts.push(`Căn cứ AI viện dẫn:\n${last.citations.map((c) => `- ${shortCitation(c)}`).join("\n")}`);
  return { practiceArea: area?.[1] ?? "other", description: parts.join("\n\n").slice(0, MAX_DESCRIPTION) };
}

export function downloadRecord(session: ChatSession): void {
  const time = (iso: string) => new Date(iso).toLocaleString("vi-VN");
  const lines = [
    "BIÊN BẢN TRAO ĐỔI SƠ BỘ VỚI TRỢ LÝ PHÁP LÝ AI",
    SITE.legalName,
    `Chủ đề: ${session.title}`,
    `Xuất lúc: ${time(new Date().toISOString())}`,
    "",
    ...session.messages.flatMap((m) => [
      `[${time(m.createdAt)}] ${m.sender === "user" ? "Khách hàng" : "Trợ lý AI"}:`,
      m.sender === "user" ? m.text : plainText(m.text),
      ...(m.citations?.length ? ["Căn cứ pháp lý:", ...m.citations.map((c) => `- ${c}`)] : []),
      "",
    ]),
    `Lưu ý: ${CHAT_DISCLAIMER}`,
  ];
  // The byte order mark makes Windows Notepad and Word read the file as UTF-8.
  const url = URL.createObjectURL(new Blob(["\uFEFF", lines.join("\r\n")], { type: "text/plain;charset=utf-8" }));
  const link = document.createElement("a");
  link.href = url;
  link.download = `bien-ban-tu-van-${vietnamDay(new Date(session.updatedAt))}.txt`;
  link.click();
  setTimeout(() => URL.revokeObjectURL(url));
}
