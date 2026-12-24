"use client";

import { useState } from "react";
import { Calendar, Check, ChevronDown, Copy, Scale } from "lucide-react";
import { Markdown } from "@/components/ui/Markdown";
import { cn } from "@/lib/cn";
import type { ChatMessage } from "@/types/chat";

function CopyButton({ text }: { text: string }) {
  const [copied, setCopied] = useState(false);

  async function copy() {
    await navigator.clipboard.writeText(text);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  }

  return (
    <button type="button" onClick={copy} className="inline-flex items-center gap-1 text-xs text-charcoal-600 hover:text-navy-900">
      {copied ? <Check className="h-3.5 w-3.5 text-success-600" /> : <Copy className="h-3.5 w-3.5" />}
      {copied ? "Đã sao chép" : "Sao chép"}
    </button>
  );
}

function Citation({ breadcrumb }: { breadcrumb: string }) {
  const parts = breadcrumb.split(" > ");
  return (
    <li>
      <span className="font-semibold text-navy-900">{parts[0]}</span>
      {parts.length > 1 && <span className="block text-charcoal-600">{parts.at(-1)}</span>}
    </li>
  );
}

export function ChatMessageItem({ message, onConsult }: { message: ChatMessage; onConsult: () => void }) {
  const time = new Date(message.createdAt).toLocaleTimeString("vi-VN", { hour: "2-digit", minute: "2-digit" });

  if (message.sender === "user") {
    return (
      <div className="flex flex-col items-end">
        <p className="max-w-[85%] whitespace-pre-wrap break-words rounded-2xl rounded-tr-sm bg-navy-900 px-4 py-3 text-sm leading-relaxed text-white">
          {message.text}
        </p>
        <span className="mt-1 text-xs text-charcoal-600">{time}</span>
      </div>
    );
  }

  return (
    <div className="w-full">
      <div
        className={cn(
          "rounded-2xl rounded-tl-sm border bg-white px-4 py-3 text-sm",
          message.failed ? "border-warning-600" : "border-neutral-300"
        )}
      >
        <Markdown>{message.text}</Markdown>
        {!!message.citations?.length && (
          <details className="group mt-3 rounded-lg bg-neutral-100 p-3 text-xs">
            <summary className="flex cursor-pointer list-none items-center justify-between font-semibold text-navy-900">
              <span className="flex items-center gap-1.5">
                <Scale className="h-3.5 w-3.5 text-gold-600" />
                Căn cứ pháp lý đối chiếu ({message.citations.length})
              </span>
              <ChevronDown className="h-3.5 w-3.5 transition-transform group-open:rotate-180" />
            </summary>
            <ul className="mt-2 space-y-2 border-t border-neutral-300 pt-2">
              {message.citations.map((citation) => (
                <Citation key={citation} breadcrumb={citation} />
              ))}
            </ul>
          </details>
        )}
        <div className="mt-3 flex flex-wrap items-center gap-4 border-t border-neutral-300 pt-3">
          <button
            type="button"
            onClick={onConsult}
            className="inline-flex items-center gap-1.5 rounded-pill bg-navy-900 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-navy-700"
          >
            <Calendar className="h-3.5 w-3.5 text-gold-600" />
            {message.failed ? "Gửi câu hỏi cho luật sư" : "Đặt lịch Luật sư tư vấn vụ việc này"}
          </button>
          {!message.failed && <CopyButton text={message.text} />}
        </div>
      </div>
      <span className="mt-1 block text-xs text-charcoal-600">{time}</span>
    </div>
  );
}

export function TypingIndicator() {
  return (
    <p role="status" className="w-fit animate-pulse rounded-2xl border border-neutral-300 bg-white px-4 py-3 text-xs text-charcoal-600">
      Đang tra cứu quy định pháp luật...
    </p>
  );
}
