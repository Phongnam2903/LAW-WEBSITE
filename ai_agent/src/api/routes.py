import logging

from fastapi import APIRouter, HTTPException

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
