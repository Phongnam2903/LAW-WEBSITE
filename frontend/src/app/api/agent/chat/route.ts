import { NextResponse } from "next/server";
import { env } from "@/config/env";

const MAX_CHARS = 5000;
const MAX_TURNS = 6;
/** Longer than a normal answer (1-3 s) because a first question may have to load the search index. */
const TIMEOUT_MS = 35_000;

/** Same limits as the agent, so a bad request is refused here instead of looking like an outage. */
function isTurn(value: unknown): boolean {
  if (typeof value !== "object" || value === null) return false;
  const { role, content } = value as Record<string, unknown>;
  return (
    (role === "user" || role === "assistant") &&
    typeof content === "string" &&
    content.length > 0 &&
    content.length <= MAX_CHARS
  );
}

export async function POST(request: Request) {
  const body = await request.json().catch(() => null);
  const message = typeof body?.message === "string" ? body.message.trim() : "";
  const history = body?.history ?? [];

  if (!message || message.length > MAX_CHARS) {
    return NextResponse.json({ error: "Câu hỏi phải có từ 1 đến 5.000 ký tự." }, { status: 400 });
  }
  if (!Array.isArray(history) || history.length > MAX_TURNS || !history.every(isTurn)) {
    return NextResponse.json({ error: "Lịch sử hội thoại không hợp lệ." }, { status: 400 });
  }

  try {
    const response = await fetch(`${env.aiAgentUrl}/api/v1/chat`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ message, history: history.map(({ role, content }) => ({ role, content })) }),
      signal: AbortSignal.timeout(TIMEOUT_MS),
    });
    if (!response.ok) throw new Error(`AI agent answered with status ${response.status}`);
    // The rest of the answer names internal models and scores; visitors do not need it.
    const { response: text, citations } = await response.json();
    return NextResponse.json({ response: text, citations });
  } catch (error) {
    console.error("AI agent request failed:", error);
    return NextResponse.json({ error: "Trợ lý AI đang gián đoạn." }, { status: 503 });
  }
}
