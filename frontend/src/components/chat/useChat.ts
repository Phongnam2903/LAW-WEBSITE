"use client";

import { useSyncExternalStore } from "react";
import { useRouter } from "next/navigation";
import { getServerSnapshot, getSnapshot, subscribe } from "@/lib/chat-store";
import { toPrefill } from "@/lib/chat-export";
import { savePrefill } from "@/lib/consultation-prefill";

export function useChat() {
  const state = useSyncExternalStore(subscribe, getSnapshot, getServerSnapshot);
  const router = useRouter();
  const session = state.sessions.find((s) => s.id === state.activeId);

  const isTyping = state.pendingId !== null && state.pendingId === state.activeId;

  return {
    sessions: state.sessions,
    session,
    messages: session?.messages ?? [],
    /** One question at a time, whichever conversation asked it. */
    isBusy: state.pendingId !== null,
    isTyping,
    /** The answer as far as it has been written, in the conversation that waits for it. */
    draft: isTyping ? state.draft : "",
    /** Opens the consultation form with the current conversation already filled in. */
    consult() {
      if (session) savePrefill(toPrefill(session));
      router.push("/consultation");
    },
  };
}
