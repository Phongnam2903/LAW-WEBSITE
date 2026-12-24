import { NextResponse } from "next/server";
import { env } from "@/config/env";
import { clientIp, rateLimiter } from "@/lib/rate-limit";

const MAX_CHARS = 5000;
const MAX_TURNS = 6;
/** For the whole answer. Normal ones take a few seconds; the local fallback model needs far longer. */
const TIMEOUT_MS = 90_000;

/** Every answer costs money or quota. People in one office share an address, so the limits leave room. */
const perMinute = rateLimiter(10, 60_000);
const perDay = rateLimiter(200, 24 * 60 * 60_000);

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

/** Answers with one JSON event per line, as the agent sends them (see ai_agent/src/api/routes.py). */
export async function POST(request: Request) {
  const ip = clientIp(request);
  if (perMinute(ip) || perDay(ip)) {
    return NextResponse.json({ error: "Bạn đã hỏi quá nhiều câu trong thời gian ngắn. Vui lòng thử lại sau ít phút." }, { status: 429 });
  }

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
    const response = await fetch(`${env.aiAgentUrl}/api/v1/chat/stream`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ message, history: history.map(({ role, content }) => ({ role, content })) }),
      // Closing the page stops the answer too.
      signal: AbortSignal.any([request.signal, AbortSignal.timeout(TIMEOUT_MS)]),
    });
    if (!response.ok) throw new Error(`AI agent answered with status ${response.status}`);
    return new Response(response.body, {
      headers: { "Content-Type": "application/x-ndjson; charset=utf-8", "Cache-Control": "no-store", "X-Accel-Buffering": "no" },
    });
  } catch (error) {
    console.error("AI agent request failed:", error);
    return NextResponse.json({ error: "Trợ lý AI đang gián đoạn." }, { status: 503 });
  }
}
