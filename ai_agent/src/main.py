import threading
from contextlib import asynccontextmanager

# Legal AI Agent Service (v3.3 - Gemini 3.5 Flash-Lite)
from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from src.agents.nodes.example_node import warm_up
from src.api.routes import router
from src.config import get_settings


@asynccontextmanager
async def lifespan(app: FastAPI):
    settings = get_settings()
    print(f"Starting {settings.app_name} in {settings.app_env} mode")
    if settings.app_env == "production":
        # Nạp trước để câu hỏi đầu tiên sau khi khởi động không phải chờ
        threading.Thread(target=warm_up, daemon=True).start()
    yield
    print("Shutting down...")


app = FastAPI(
    title="AI-Agent",
    description="AI Agent built with LangGraph",
    version="1.0.0",
    lifespan=lifespan,
)

settings = get_settings()
app.add_middleware(
    CORSMiddleware,
    allow_origins=settings.cors_origins.split(","),
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

app.include_router(router, prefix="/api/v1")


@app.get("/health")
async def health():
    return {"status": "ok", "env": settings.app_env}
