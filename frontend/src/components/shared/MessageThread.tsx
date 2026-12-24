"use client";

import { useEffect, useRef, useState } from "react";
import { formatDateTime } from "@/components/admin/labels";
import { Button, DataState, ErrorText, inputClass } from "@/components/admin/ui";
import { useAction } from "@/components/admin/useApi";
import { cn } from "@/lib/cn";

export interface ThreadMessage {
  id: string;
  author: string;
  /** Written by the side that is reading. */
  own: boolean;
  content: string;
  createdAt: string;
}

/** The conversation about a case, shared by the workspace and the client portal. */
export function MessageThread({ messages, onSend, closedNote }: {
  /** Newest first, as the API lists them. */
  messages: ThreadMessage[];
  onSend: (content: string) => Promise<unknown>;
  /** Why nobody can write now; replaces the form. */
  closedNote?: string;
}) {
  const [content, setContent] = useState("");
  const { busy, error, run } = useAction();
  const list = useRef<HTMLUListElement>(null);
  const newest = messages[0]?.id;

  useEffect(() => {
    list.current?.scrollTo({ top: list.current.scrollHeight });
  }, [newest]);

  async function send() {
    if (await run(() => onSend(content))) setContent("");
  }

  return (
    <div className="space-y-4">
      <DataState loading={false} empty={messages.length === 0 && "Chưa có tin nhắn"} />
      <ul ref={list} className="max-h-96 space-y-3 overflow-y-auto text-sm">
        {messages.toReversed().map((m) => (
          <li key={m.id} className={cn("flex flex-col", m.own && "items-end")}>
            <p className={cn("max-w-[85%] whitespace-pre-wrap break-words rounded-xl px-3 py-2", m.own ? "bg-navy-900 text-white" : "bg-neutral-100")}>
              {m.content}
            </p>
            <span className="mt-1 text-xs text-charcoal-600">{m.author}, {formatDateTime(m.createdAt)}</span>
          </li>
        ))}
      </ul>
      {closedNote ? (
        <p className="text-sm text-charcoal-600">{closedNote}</p>
      ) : (
        <div className="space-y-2">
          <textarea
            aria-label="Tin nhắn"
            placeholder="Nhập tin nhắn"
            rows={3}
            maxLength={5000}
            value={content}
            onChange={(e) => setContent(e.target.value)}
            className={inputClass}
          />
          <ErrorText>{error}</ErrorText>
          <Button disabled={busy || !content.trim()} onClick={send}>Gửi tin nhắn</Button>
        </div>
      )}
    </div>
  );
}
