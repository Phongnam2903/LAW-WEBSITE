import { ChatRefusedError, sendChatMessage } from "@/services/chat-service";
import type { ChatMessage, ChatSession, ChatTurn } from "@/types/chat";

/**
 * Conversations live only in this browser's localStorage. One store serves the floating widget and
 * the /chat page, so a conversation carries on when the visitor moves between them.
 */
const KEY = "chat-sessions";
const MAX_SESSIONS = 20;
const HISTORY_TURNS = 6;
const HISTORY_CHARS = 1500;

export interface ChatState {
  sessions: ChatSession[];
  /** Null shows an empty conversation, which becomes a session with its first question. */
  activeId: string | null;
  /** The session that is waiting for an answer. */
  pendingId: string | null;
  /** What has been written of that answer so far. */
  draft: string;
}

const EMPTY: ChatState = { sessions: [], activeId: null, pendingId: null, draft: "" };
let state = EMPTY;
let loaded = false;
const listeners = new Set<() => void>();

function readSaved(): Pick<ChatState, "sessions" | "activeId"> {
  try {
    const saved = JSON.parse(localStorage.getItem(KEY) ?? "null");
    if (Array.isArray(saved?.sessions)) return { sessions: saved.sessions, activeId: saved.activeId ?? null };
  } catch {
    // Unreadable or blocked storage: start with no history.
  }
  return { sessions: [], activeId: null };
}

function show(change: Partial<ChatState>): void {
  state = { ...state, ...change };
  listeners.forEach((listener) => listener());
}

function update(change: Partial<ChatState>): void {
  state = { ...state, ...change };
  try {
    localStorage.setItem(KEY, JSON.stringify({ sessions: state.sessions, activeId: state.activeId }));
  } catch {
    // Storage may be full or blocked; the conversation still works until the page is closed.
  }
  listeners.forEach((listener) => listener());
}

function onStorage(event: StorageEvent): void {
  if (event.key !== KEY && event.key !== null) return;
  // Another tab changed the list. This tab keeps its own open conversation while that still exists.
  const { sessions } = readSaved();
  state = { ...state, sessions, activeId: sessions.some((s) => s.id === state.activeId) ? state.activeId : null };
  listeners.forEach((listener) => listener());
}

export function subscribe(listener: () => void): () => void {
  if (listeners.size === 0) window.addEventListener("storage", onStorage);
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
    if (listeners.size === 0) window.removeEventListener("storage", onStorage);
  };
}

export function getSnapshot(): ChatState {
  if (!loaded) {
    loaded = true;
    state = { ...EMPTY, ...readSaved() };
  }
  return state;
}

export function getServerSnapshot(): ChatState {
  return EMPTY;
}

export function openSession(id: string | null): void {
  update({ activeId: id });
}

export function deleteSession(id: string): void {
  update({
    sessions: state.sessions.filter((s) => s.id !== id),
    activeId: state.activeId === id ? null : state.activeId,
  });
}

export function deleteAllSessions(): void {
  update({ sessions: [], activeId: null });
}

function append(sessionId: string, message: ChatMessage): void {
  const session = state.sessions.find((s) => s.id === sessionId);
  // Deleted while the answer was on its way.
  if (!session) return;
  const updated = { ...session, updatedAt: message.createdAt, messages: [...session.messages, message] };
  update({ sessions: [updated, ...state.sessions.filter((s) => s.id !== sessionId)] });
}

export function markRated(messageId: string): void {
  update({
    sessions: state.sessions.map((session) => ({
      ...session,
      messages: session.messages.map((m) => (m.id === messageId ? { ...m, rated: true } : m)),
    })),
  });
}

/** The last answered exchanges. A question that failed has no answer to follow up on. */
export function historyOf(messages: ChatMessage[]): ChatTurn[] {
  return messages
    .filter((m, i) => !m.failed && !(m.sender === "user" && messages[i + 1]?.failed))
    .slice(-HISTORY_TURNS)
    .map((m) => ({ role: m.sender === "user" ? "user" : "assistant", content: m.text.slice(0, HISTORY_CHARS) }));
}

function newMessage(sender: ChatMessage["sender"], text: string, extra: Partial<ChatMessage> = {}): ChatMessage {
  return { id: crypto.randomUUID(), sender, text, createdAt: new Date().toISOString(), ...extra };
}

export async function ask(text: string): Promise<void> {
  const question = text.trim();
  if (!question || state.pendingId) return;

  let session = state.sessions.find((s) => s.id === state.activeId);
  if (!session) {
    session = {
      id: crypto.randomUUID(),
      title: question.length > 60 ? `${question.slice(0, 60)}...` : question,
      updatedAt: new Date().toISOString(),
      messages: [],
    };
    update({ sessions: [session, ...state.sessions].slice(0, MAX_SESSIONS), activeId: session.id });
  }
  const { id } = session;
  const history = historyOf(session.messages);
  append(id, newMessage("user", question));
  update({ pendingId: id });

  try {
    const answer = await sendChatMessage(question, history, (draft) => show({ draft }));
    append(id, newMessage("bot", answer.response, { citations: answer.citations }));
  } catch (cause) {
    append(
      id,
      newMessage(
        "bot",
        cause instanceof ChatRefusedError
          ? cause.message
          : "Trợ lý AI đang gián đoạn nên chưa trả lời được câu hỏi này. Bạn có thể thử lại sau ít phút, hoặc gửi câu hỏi cho luật sư.",
        { failed: true }
      )
    );
  } finally {
    show({ pendingId: null, draft: "" });
  }
}
