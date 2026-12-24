import json

import httpx
import pytest

from src.agents.nodes import example_node
from src.services.rag_service import LegalRAGService, ModelUnavailableError


def rag(handler) -> LegalRAGService:
    service = LegalRAGService(llm_provider="gemini", gemini_api_key="test")
    service._http = httpx.Client(transport=httpx.MockTransport(handler))
    return service


def sse(*texts: str) -> httpx.Response:
    lines = [json.dumps({"candidates": [{"content": {"parts": [{"text": t}]}}]}) for t in texts]
    return httpx.Response(200, text="".join(f"data: {line}\n\n" for line in lines))


def model_of(request: httpx.Request) -> str:
    return request.url.path.rsplit("/", 1)[-1].split(":")[0]


def test_gemini_pieces_arrive_in_order():
    pieces: list[str] = []
    text, provider = rag(lambda _: sse("Theo ", "Điều 5")).generate("?", pieces.append)
    assert pieces == ["Theo ", "Điều 5"]
    assert text == "Theo Điều 5"
    assert "gemini-3.5-flash-lite" in provider


def test_model_out_of_daily_quota_is_skipped_next_time():
    calls: list[str] = []

    def handler(request):
        calls.append(model_of(request))
        if len(calls) == 1:
            return httpx.Response(429, text='{"quotaId": "GenerateRequestsPerDayPerProjectPerModel"}')
        return sse("Được")

    service = rag(handler)
    assert service.generate("a")[0] == "Được"
    assert service.generate("b")[0] == "Được"
    assert calls == ["gemini-3.5-flash-lite", "gemini-flash-lite-latest", "gemini-flash-lite-latest"]


def test_falls_back_to_ollama_only_before_the_first_word():
    def broken_midway(request):
        if "generateContent" not in request.url.path and "streamGenerateContent" not in request.url.path:
            return httpx.Response(200, text='{"response": "Từ Ollama"}\n')
        return httpx.Response(404, text="")

    assert rag(broken_midway).generate("?", lambda _: None)[0] == "Từ Ollama"

    service = rag(broken_midway)

    def dies(model, prompt):
        yield "Nửa câu"
        raise httpx.ReadError("mất kết nối")

    service._stream_gemini = dies
    with pytest.raises(httpx.ReadError):
        service.generate("?", lambda _: None)


def test_busy_models_get_one_more_round(monkeypatch):
    monkeypatch.setattr("src.services.rag_service.time.sleep", lambda _: None)
    service = rag(lambda _: httpx.Response(503, text=""))
    rounds: list[str] = []
    service._stream_gemini = lambda model, prompt: _busy(rounds, model)
    with pytest.raises(ModelUnavailableError):
        service._generate_with_gemini("?", lambda pieces: "".join(pieces))
    assert len(rounds) == 2 * len(set(rounds))


def _busy(rounds: list[str], model: str):
    rounds.append(model)
    raise ModelUnavailableError("bận", busy=True)
    yield


@pytest.mark.asyncio
async def test_stream_endpoint_sends_pieces_then_the_whole_answer(client, monkeypatch):
    class Chunk:
        breadcrumbs = "Luật Đất đai 2024 > Điều 5"
        content = "..."

    class Rag:
        def retrieve(self, query):
            return [(Chunk(), 1.0)]

        def generate_answer(self, query, retrieved, on_text):
            assert retrieved[0][0].breadcrumbs == Chunk.breadcrumbs
            on_text("Xin ")
            on_text("chào")
            return {"response": "Xin chào", "citations": [Chunk.breadcrumbs], "analysis": "gemini", "sources": [{"score": 1}]}

    monkeypatch.setattr(example_node, "_rag_service", Rag())
    response = await client.post("/api/v1/chat/stream", json={"message": "Điều kiện chuyển nhượng quyền sử dụng đất?"})
    events = [json.loads(line) for line in response.text.splitlines()]
    assert events == [
        {"type": "delta", "text": "Xin "},
        {"type": "delta", "text": "chào"},
        {"type": "done", "response": "Xin chào", "citations": [Chunk.breadcrumbs]},
    ]


@pytest.mark.asyncio
async def test_stream_reports_failure_without_details(client, monkeypatch):
    class Rag:
        def retrieve(self, query):
            raise RuntimeError("http://noi-bo:11434 từ chối")

    monkeypatch.setattr(example_node, "_rag_service", Rag())
    response = await client.post("/api/v1/chat/stream", json={"message": "Điều kiện chuyển nhượng quyền sử dụng đất?"})
    assert [json.loads(line) for line in response.text.splitlines()] == [{"type": "error"}]
