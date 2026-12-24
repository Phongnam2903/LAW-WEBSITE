import json
import logging
from collections.abc import AsyncIterator

from fastapi import APIRouter, HTTPException
from fastapi.responses import StreamingResponse

from src.agents.graph import agent
from src.models.schemas import ChatRequest, ChatResponse

logger = logging.getLogger(__name__)

router = APIRouter()


@router.post("/chat", response_model=ChatResponse)
async def chat(request: ChatRequest) -> ChatResponse:
    """Chat với Legal AI agent."""
    try:
        result = await agent.ainvoke({"query": request.message, "history": [turn.model_dump() for turn in request.history]})
        metadata = result.get("metadata", {}) or {}
        return ChatResponse(
            response=result.get("response", ""),
            analysis=result.get("analysis", ""),
            citations=metadata.get("citations", []),
            has_grounding=metadata.get("has_grounding", True),
            intent=result.get("intent") or metadata.get("intent"),
            action=metadata.get("action"),
            sources=metadata.get("sources", []),
        )
    except Exception:
        logger.exception("Không trả lời được câu hỏi")
        raise HTTPException(status_code=503, detail="Trợ lý AI tạm thời gián đoạn") from None


@router.post("/chat/stream")
async def chat_stream(request: ChatRequest) -> StreamingResponse:
    """Như /chat nhưng trả lời dần, mỗi dòng một sự kiện JSON.

    {"type": "delta", "text"} lặp lại, rồi {"type": "done", "response", "citations"} mang câu trả lời đầy đủ,
    hoặc {"type": "error"}. Chỉ gồm những gì khách được thấy, không có tên mô hình hay điểm số.
    """
    query = {"query": request.message, "history": [turn.model_dump() for turn in request.history]}

    async def events() -> AsyncIterator[str]:
        def line(**event) -> str:
            return json.dumps(event, ensure_ascii=False) + "\n"

        try:
            result: dict = {}
            async for mode, chunk in agent.astream(query, stream_mode=["custom", "values"]):
                if mode == "custom":
                    yield line(type="delta", text=chunk)
                else:
                    result = chunk
            metadata = result.get("metadata") or {}
            yield line(type="done", response=result.get("response", ""), citations=metadata.get("citations", []))
        except Exception:
            logger.exception("Không trả lời được câu hỏi")
            yield line(type="error")

    return StreamingResponse(events(), media_type="application/x-ndjson", headers={"X-Accel-Buffering": "no"})


@router.get("/status")
async def agent_status():
    """Kiểm tra trạng thái agent và mô hình suy luận đang hoạt động."""
    from src.config import get_settings

    settings = get_settings()
    active_provider = "gemini" if (settings.llm_provider == "gemini" and settings.gemini_api_key) else "ollama"
    return {
        "status": "ready",
        "agent": "Legal RAG Agent v1.0",
        "provider": active_provider,
        "llm_model": settings.gemini_model if active_provider == "gemini" else settings.ollama_model,
        "embed_model": settings.ollama_embed_model,
        "gemini_configured": bool(settings.gemini_api_key),
    }
