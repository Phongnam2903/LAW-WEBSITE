from __future__ import annotations

from typing import TypedDict


class AgentState(TypedDict, total=False):
    """State schema cho LangGraph agent.

    Mỗi node đọc và ghi vào state này.
    total=False cho phép tất cả fields là optional.
    """

    query: str
    # Các lượt trước của phiên, cũ trước mới sau: {"role": "user" | "assistant", "content": str}
    history: list[dict[str, str]]
    context: str
    # Kết quả tra cứu của analyze_node, để respond_node không phải tra cứu lại: [(LegalChunk, điểm)]
    retrieved: list
    analysis: str
    response: str
    error: str
    metadata: dict
    intent: str
