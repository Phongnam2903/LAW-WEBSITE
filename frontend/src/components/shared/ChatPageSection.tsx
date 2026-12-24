"use client";

import { useEffect, useRef, useState, type KeyboardEvent } from "react";
import Link from "next/link";
import { ArrowLeft, Calendar, Download, MessageSquare, Plus, Scale, Send, Trash2, X } from "lucide-react";
import { ChatMessages } from "@/components/chat/ChatMessageItem";
import { useChat } from "@/components/chat/useChat";
import { cn } from "@/lib/cn";
import { downloadRecord } from "@/lib/chat-export";
import { CHAT_DISCLAIMER, CHAT_TOPICS, QUICK_PROMPTS, type ChatTopic } from "@/lib/chat-prompts";
import { ask, deleteAllSessions, deleteSession, openSession } from "@/lib/chat-store";
import { SITE } from "@/lib/site";

export function ChatPageSection() {
  const chat = useChat();
  const [topic, setTopic] = useState<ChatTopic>("all");
  const [input, setInput] = useState("");
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const endRef = useRef<HTMLDivElement>(null);
  const isEmpty = chat.messages.length === 0;

  // Only once, as the first words appear: following every word would pull the page away from the reader.
  const hasDraft = chat.draft !== "";

  useEffect(() => {
    if (!isEmpty) endRef.current?.scrollIntoView({ block: "end" });
  }, [isEmpty, chat.session?.id, chat.messages.length, chat.isTyping, hasDraft]);

  function submit() {
    if (!input.trim() || chat.isBusy) return;
    void ask(input);
    setInput("");
  }

  function handleKeyDown(event: KeyboardEvent<HTMLTextAreaElement>) {
    // Vietnamese input methods use Enter to finish a word while composing.
    if (event.key === "Enter" && !event.shiftKey && !event.nativeEvent.isComposing) {
      event.preventDefault();
      submit();
    }
  }

  function open(id: string | null) {
    openSession(id);
    setSidebarOpen(false);
  }

  return (
    <div className="flex h-dvh overflow-hidden bg-white text-charcoal-900">
      <aside
        className={cn(
          "fixed inset-y-0 left-0 z-40 w-72 flex-col border-r border-neutral-300 bg-neutral-100 md:static md:flex",
          sidebarOpen ? "flex" : "hidden"
        )}
      >
        <div className="flex items-center justify-between border-b border-neutral-300 px-5 py-4">
          <Link href="/" className="flex items-center gap-2.5 font-serif text-lg font-bold text-navy-900">
            <Scale className="h-5 w-5 text-gold-600" />
            {SITE.name}
          </Link>
          <button type="button" onClick={() => setSidebarOpen(false)} aria-label="Đóng thanh bên" className="rounded-lg p-1 md:hidden">
            <X className="h-5 w-5" />
          </button>
        </div>
        <div className="p-3">
          <button
            type="button"
            onClick={() => open(null)}
            className="flex w-full items-center justify-center gap-2 rounded-xl border border-neutral-300 bg-white py-2.5 text-sm font-semibold text-navy-900 hover:border-navy-700"
          >
            <Plus className="h-4 w-4 text-gold-600" />
            Cuộc trò chuyện mới
          </button>
        </div>
        <div className="flex-1 overflow-y-auto px-3">
          <h2 className="px-2 pb-2 text-xs font-semibold text-charcoal-600">Lịch sử trên thiết bị này</h2>
          {chat.sessions.length === 0 && <p className="px-2 text-xs text-charcoal-600">Chưa có cuộc trò chuyện nào.</p>}
          <ul className="space-y-1">
            {chat.sessions.map((session) => (
              <li
                key={session.id}
                className={cn("flex items-center rounded-lg", session.id === chat.session?.id ? "bg-white shadow-sm" : "hover:bg-white/60")}
              >
                <button
                  type="button"
                  onClick={() => open(session.id)}
                  aria-current={session.id === chat.session?.id || undefined}
                  className="min-w-0 flex-1 px-3 py-2 text-left text-sm"
                >
                  <span className="block truncate">{session.title}</span>
                  <span className="text-xs text-charcoal-600">{new Date(session.updatedAt).toLocaleDateString("vi-VN")}</span>
                </button>
                <button
                  type="button"
                  onClick={() => window.confirm(`Xóa cuộc trò chuyện "${session.title}"?`) && deleteSession(session.id)}
                  aria-label={`Xóa ${session.title}`}
                  className="mr-1 rounded-lg p-2 text-charcoal-600 hover:text-danger-600"
                >
                  <Trash2 className="h-4 w-4" />
                </button>
              </li>
            ))}
          </ul>
        </div>
        <div className="space-y-2 border-t border-neutral-300 p-4 text-sm">
          {chat.sessions.length > 0 && (
            <button
              type="button"
              onClick={() => window.confirm("Xóa toàn bộ lịch sử trò chuyện trên thiết bị này?") && deleteAllSessions()}
              className="text-charcoal-600 underline hover:text-danger-600"
            >
              Xóa toàn bộ lịch sử
            </button>
          )}
          <Link href="/" className="flex items-center gap-2 text-charcoal-600 hover:text-navy-900">
            <ArrowLeft className="h-4 w-4" />
            Về trang chủ
          </Link>
        </div>
      </aside>
      {sidebarOpen && (
        <button type="button" aria-label="Đóng thanh bên" onClick={() => setSidebarOpen(false)} className="fixed inset-0 z-30 bg-black/40 md:hidden" />
      )}

      <main className="flex min-w-0 flex-1 flex-col">
        <header className="flex h-16 items-center justify-between gap-3 border-b border-neutral-300 px-4 md:px-6">
          <div className="flex min-w-0 items-center gap-2">
            <button type="button" onClick={() => setSidebarOpen(true)} aria-label="Mở lịch sử trò chuyện" className="rounded-lg p-2 hover:bg-neutral-100 md:hidden">
              <MessageSquare className="h-5 w-5" />
            </button>
            <h1 className="truncate font-serif font-semibold text-navy-900">Trợ lý Pháp lý AI Nghiệp Hưng</h1>
          </div>
          <div className="flex shrink-0 items-center gap-2 text-xs">
            {chat.session && (
              <button
                type="button"
                onClick={() => downloadRecord(chat.session!)}
                aria-label="Tải biên bản tóm tắt tư vấn"
                title="Tải biên bản tóm tắt tư vấn"
                className="inline-flex items-center gap-1.5 rounded-lg border border-neutral-300 px-3 py-1.5 hover:bg-neutral-100"
              >
                <Download className="h-3.5 w-3.5" />
                <span className="hidden sm:inline">Tải biên bản</span>
              </button>
            )}
            <button type="button" onClick={chat.consult} className="inline-flex items-center gap-1.5 rounded-pill bg-navy-900 px-4 py-1.5 font-semibold text-white hover:bg-navy-700">
              <Calendar className="h-3.5 w-3.5 text-gold-600" />
              Gặp luật sư
            </button>
          </div>
        </header>

        <div className="flex-1 overflow-y-auto bg-neutral-100 p-4 md:p-6">
          <div className="mx-auto max-w-3xl space-y-6">
            {isEmpty && (
              <>
                <div>
                  <h2 className="font-serif text-2xl font-semibold text-navy-900">Bạn cần tra cứu vấn đề gì?</h2>
                  <p className="mt-2 text-sm leading-relaxed text-charcoal-600">
                    Trợ lý trả lời dựa trên Luật Đất đai 2024, Bộ luật Dân sự 2015, Luật Hôn nhân và Gia đình 2014, Luật Doanh
                    nghiệp 2020 và Bộ luật Lao động 2019, kèm điều luật viện dẫn. Không nhập tên, số giấy tờ hoặc thông tin
                    nhận dạng khi đặt câu hỏi.
                  </p>
                </div>
                <div role="group" aria-label="Chủ đề" className="flex flex-wrap gap-2">
                  {CHAT_TOPICS.map((t) => (
                    <button
                      key={t.id}
                      type="button"
                      aria-pressed={topic === t.id}
                      onClick={() => setTopic(t.id)}
                      className={cn(
                        "rounded-pill border px-3 py-1.5 text-xs font-medium",
                        topic === t.id ? "border-navy-900 bg-navy-900 text-white" : "border-neutral-300 bg-white hover:border-navy-700"
                      )}
                    >
                      {t.label}
                    </button>
                  ))}
                </div>
                <div className="grid gap-3 sm:grid-cols-2">
                  {QUICK_PROMPTS.filter((p) => topic === "all" || p.area === topic).map((p) => (
                    <button
                      key={p.title}
                      type="button"
                      disabled={chat.isBusy}
                      onClick={() => ask(p.prompt)}
                      className="rounded-xl border border-neutral-300 bg-white p-4 text-left hover:border-navy-700"
                    >
                      <span className="block text-sm font-semibold text-navy-900">{p.title}</span>
                      <span className="mt-1 block text-xs leading-relaxed text-charcoal-600">{p.prompt}</span>
                    </button>
                  ))}
                </div>
              </>
            )}
            <ChatMessages messages={chat.messages} draft={chat.draft} isTyping={chat.isTyping} onConsult={chat.consult} />
            <div ref={endRef} />
          </div>
        </div>

        <footer className="border-t border-neutral-300 p-4">
          <form
            onSubmit={(e) => {
              e.preventDefault();
              submit();
            }}
            className="mx-auto flex max-w-3xl items-end gap-2"
          >
            <textarea
              rows={2}
              maxLength={5000}
              aria-label="Câu hỏi pháp lý"
              placeholder="Nhập câu hỏi. Enter để gửi, Shift + Enter để xuống dòng."
              value={input}
              onChange={(e) => setInput(e.target.value)}
              onKeyDown={handleKeyDown}
              className="flex-1 resize-none rounded-xl border border-neutral-300 px-4 py-3 text-sm outline-none focus:border-navy-700"
            />
            <button
              type="submit"
              disabled={!input.trim() || chat.isBusy}
              aria-label="Gửi câu hỏi"
              className="rounded-xl bg-navy-900 p-3.5 text-white hover:bg-navy-700 disabled:opacity-40"
            >
              <Send className="h-5 w-5" />
            </button>
          </form>
          <p className="mx-auto mt-2 max-w-3xl text-xs leading-snug text-charcoal-600">{CHAT_DISCLAIMER}</p>
        </footer>
      </main>
    </div>
  );
}
