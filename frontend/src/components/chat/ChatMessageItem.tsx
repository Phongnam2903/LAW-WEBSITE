"use client";

import { useState } from "react";
import { Calendar, Check, ChevronDown, Copy, Scale, ThumbsDown, ThumbsUp } from "lucide-react";
import { Markdown } from "@/components/ui/Markdown";
import { markRated } from "@/lib/chat-store";
import { cn } from "@/lib/cn";
import { sendFeedback } from "@/services/chat-service";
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

/** Conversations stay in the browser; rating an answer is the one thing that sends it to the firm, so it asks first. */
function Feedback({ message, question }: { message: ChatMessage; question: string }) {
  const [helpful, setHelpful] = useState<boolean | null>(null);
  const [comment, setComment] = useState("");
  const [status, setStatus] = useState<"idle" | "sending" | "failed">("idle");

  if (message.rated) return <span role="status" className="text-xs text-success-600">Cảm ơn bạn đã góp ý.</span>;

  async function send() {
    if (helpful === null) return;
    setStatus("sending");
    try {
      await sendFeedback(helpful, question, message.text, comment);
      markRated(message.id);
    } catch {
      setStatus("failed");
    }
  }

  return (
    <>
      <span className="flex items-center gap-1">
        {[true, false].map((value) => (
          <button
            key={String(value)}
            type="button"
            aria-pressed={helpful === value}
            aria-label={value ? "Câu trả lời hữu ích" : "Câu trả lời chưa đúng"}
            title={value ? "Hữu ích" : "Chưa đúng"}
            onClick={() => setHelpful(helpful === value ? null : value)}
            className={cn("rounded-lg p-1.5 hover:bg-neutral-100", helpful === value ? "text-navy-900" : "text-charcoal-600")}
          >
            {value ? <ThumbsUp className="h-3.5 w-3.5" /> : <ThumbsDown className="h-3.5 w-3.5" />}
          </button>
        ))}
      </span>
      {helpful !== null && (
        <div className="w-full space-y-2 text-xs">
          <textarea
            aria-label="Góp ý thêm (không bắt buộc)"
            placeholder={helpful ? "Góp ý thêm (không bắt buộc)" : "Điểm nào chưa đúng? (không bắt buộc)"}
            rows={2}
            maxLength={1000}
            value={comment}
            onChange={(e) => setComment(e.target.value)}
            className="w-full rounded-lg border border-neutral-300 p-2 outline-none focus:border-navy-700"
          />
          <p className="text-charcoal-600">Câu hỏi và câu trả lời này sẽ được gửi cho công ty để cải thiện trợ lý.</p>
          {status === "failed" && <p role="alert" className="text-danger-600">Chưa gửi được. Vui lòng thử lại.</p>}
          <button
            type="button"
            onClick={send}
            disabled={status === "sending"}
            className="rounded-lg border border-neutral-300 px-3 py-1.5 font-semibold text-navy-900 hover:bg-neutral-100 disabled:opacity-50"
          >
            Gửi góp ý
          </button>
        </div>
      )}
    </>
  );
}

export function ChatMessages({ messages, draft, isTyping, onConsult }: {
  messages: ChatMessage[];
  draft: string;
  isTyping: boolean;
  onConsult: () => void;
}) {
  return (
    <>
      {messages.map((message, i) => (
        <ChatMessageItem key={message.id} message={message} question={messages[i - 1]?.text ?? ""} onConsult={onConsult} />
      ))}
      {draft ? (
        // Announcing each piece would drown out a screen reader; the finished answer replaces this.
        <div aria-busy="true" className="w-full rounded-2xl rounded-tl-sm border border-neutral-300 bg-white px-4 py-3 text-sm">
          <Markdown>{draft}</Markdown>
        </div>
      ) : (
        isTyping && <TypingIndicator />
      )}
    </>
  );
}

function ChatMessageItem({ message, question, onConsult }: { message: ChatMessage; question: string; onConsult: () => void }) {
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
          {!message.failed && question && <Feedback message={message} question={question} />}
        </div>
      </div>
      <span className="mt-1 block text-xs text-charcoal-600">{time}</span>
    </div>
  );
}

function TypingIndicator() {
  return (
    <p role="status" className="w-fit animate-pulse rounded-2xl border border-neutral-300 bg-white px-4 py-3 text-xs text-charcoal-600">
      Đang tra cứu quy định pháp luật...
    </p>
  );
}
