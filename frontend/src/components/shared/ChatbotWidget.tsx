"use client";

import { useEffect, useRef, useState, type SubmitEvent } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { Bot, Maximize2, Plus, Scale, Send, X } from "lucide-react";
import { ChatMessages } from "@/components/chat/ChatMessageItem";
import { useChat } from "@/components/chat/useChat";
import { CHAT_DISCLAIMER, CHAT_TOPICS, QUICK_PROMPTS } from "@/lib/chat-prompts";
import { ask, openSession } from "@/lib/chat-store";

/** The first prompt of each topic. */
const STARTERS = CHAT_TOPICS.flatMap((topic) => QUICK_PROMPTS.find((p) => p.area === topic.id) ?? []);

const iconButton = "rounded-lg p-1.5 text-neutral-300 transition-colors hover:bg-white/10 hover:text-white";

export function ChatbotWidget() {
  const pathname = usePathname();
  const chat = useChat();
  const [isOpen, setIsOpen] = useState(false);
  const [input, setInput] = useState("");
  const endRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLInputElement>(null);

  // Only once, as the first words appear: following every word would pull the page away from the reader.
  const hasDraft = chat.draft !== "";

  useEffect(() => {
    if (isOpen) endRef.current?.scrollIntoView({ block: "end" });
  }, [isOpen, chat.messages.length, chat.isTyping, hasDraft]);

  useEffect(() => {
    if (isOpen) inputRef.current?.focus();
  }, [isOpen]);

  if (pathname === "/chat" || pathname === "/login" || pathname === "/forgot-password" || pathname.startsWith("/admin")) {
    return null;
  }

  function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!input.trim() || chat.isBusy) return;
    void ask(input);
    setInput("");
  }

  return (
    <div className="fixed bottom-5 right-5 z-50 flex flex-col items-end">
      {isOpen && (
        <section
          aria-label="Trợ lý pháp lý AI"
          onKeyDown={(e) => e.key === "Escape" && setIsOpen(false)}
          className="mb-3 flex h-[580px] max-h-[80vh] w-[420px] max-w-[calc(100vw-2.5rem)] flex-col overflow-hidden rounded-2xl border border-neutral-300 bg-white shadow-2xl"
        >
          <header className="flex items-center justify-between bg-navy-900 px-4 py-3 text-white">
            <span className="flex items-center gap-2.5 font-serif text-sm font-semibold">
              <Scale className="h-5 w-5 text-gold-600" />
              Trợ lý Pháp lý AI
            </span>
            <span className="flex items-center gap-1">
              <button type="button" onClick={() => openSession(null)} aria-label="Cuộc trò chuyện mới" title="Cuộc trò chuyện mới" className={iconButton}>
                <Plus className="h-4 w-4" />
              </button>
              <Link href="/chat" aria-label="Mở toàn màn hình" title="Mở toàn màn hình" className={iconButton}>
                <Maximize2 className="h-4 w-4" />
              </Link>
              <button type="button" onClick={() => setIsOpen(false)} aria-label="Đóng cửa sổ chat" title="Đóng" className={iconButton}>
                <X className="h-4 w-4" />
              </button>
            </span>
          </header>

          <div className="flex-1 space-y-4 overflow-y-auto bg-neutral-100 p-4">
            {chat.messages.length === 0 && (
              <div className="text-sm text-charcoal-900">
                <p>
                  Xin chào! Tôi giúp bạn tra cứu quy định pháp luật Việt Nam về đất đai, doanh nghiệp, lao động, dân sự và
                  hôn nhân gia đình. Bạn đang gặp vấn đề gì?
                </p>
                <div className="mt-3 flex flex-col items-start gap-2">
                  {STARTERS.map((starter) => (
                    <button
                      key={starter.title}
                      type="button"
                      disabled={chat.isBusy}
                      onClick={() => ask(starter.prompt)}
                      className="rounded-xl border border-neutral-300 bg-white px-3 py-2 text-left text-xs hover:border-gold-600"
                    >
                      {starter.prompt}
                    </button>
                  ))}
                </div>
              </div>
            )}
            <ChatMessages messages={chat.messages} draft={chat.draft} isTyping={chat.isTyping} onConsult={chat.consult} />
            <div ref={endRef} />
          </div>

          <footer className="border-t border-neutral-300 p-3">
            <form onSubmit={submit} className="flex items-center gap-2">
              <input
                ref={inputRef}
                aria-label="Câu hỏi pháp lý"
                placeholder="Nhập câu hỏi pháp lý của bạn..."
                maxLength={5000}
                value={input}
                onChange={(e) => setInput(e.target.value)}
                className="min-w-0 flex-1 rounded-pill border border-neutral-300 px-4 py-2.5 text-sm outline-none focus:border-navy-700"
              />
              <button
                type="submit"
                disabled={!input.trim() || chat.isBusy}
                aria-label="Gửi câu hỏi"
                className="rounded-full bg-navy-900 p-2.5 text-white hover:bg-navy-700 disabled:opacity-40"
              >
                <Send className="h-4 w-4" />
              </button>
            </form>
            <p className="mt-2 text-[11px] leading-snug text-charcoal-600">{CHAT_DISCLAIMER}</p>
          </footer>
        </section>
      )}

      <button
        type="button"
        onClick={() => setIsOpen(!isOpen)}
        aria-expanded={isOpen}
        aria-label={isOpen ? "Đóng trợ lý pháp lý AI" : "Mở trợ lý pháp lý AI"}
        className="flex h-14 w-14 items-center justify-center rounded-full bg-navy-900 text-gold-600 shadow-xl transition-colors hover:bg-navy-700"
      >
        {isOpen ? <X className="h-6 w-6 text-white" /> : <Bot className="h-7 w-7" />}
      </button>
    </div>
  );
}
