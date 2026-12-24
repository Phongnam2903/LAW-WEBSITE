import { apiRequest } from "@/services/api-client";
import type { ChatAnswer, ChatTurn } from "@/types/chat";

/** Carries a message written for the visitor, such as "too many questions". */
export class ChatRefusedError extends Error {}

/** Resolves to the whole answer. Until then `onText` receives everything written so far. */
export async function sendChatMessage(
  message: string,
  history: ChatTurn[],
  onText: (textSoFar: string) => void
): Promise<ChatAnswer> {
  const response = await fetch("/api/agent/chat", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ message, history }),
  });
  if (response.status === 429) throw new ChatRefusedError((await response.json()).error);
  if (!response.ok || !response.body) throw new Error(`Chat request failed with status ${response.status}`);

  const reader = response.body.pipeThrough(new TextDecoderStream()).getReader();
  let buffer = "";
  let text = "";
  for (;;) {
    const { done, value } = await reader.read();
    if (done) throw new Error("The answer ended before it was complete");
    const lines = (buffer + value).split("\n");
    buffer = lines.pop() ?? "";
    for (const line of lines) {
      const event = JSON.parse(line);
      if (event.type === "done") return { response: event.response, citations: event.citations };
      if (event.type === "error") throw new Error("The assistant could not answer");
      text += event.text;
      onText(text);
    }
  }
}

export function sendFeedback(helpful: boolean, question: string, answer: string, comment: string): Promise<void> {
  return apiRequest("/chat-feedback", {
    method: "POST",
    body: { helpful, question, answer, comment: comment.trim() || null },
  });
}
