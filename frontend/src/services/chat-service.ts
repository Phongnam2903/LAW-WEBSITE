import type { ChatApiResponse, ChatTurn } from "@/types/chat";

export async function sendChatMessage(message: string, history: ChatTurn[]): Promise<ChatApiResponse> {
  const response = await fetch("/api/agent/chat", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ message, history }),
  });
  if (!response.ok) {
    throw new Error(`Chat request failed with status ${response.status}`);
  }
  return response.json();
}
