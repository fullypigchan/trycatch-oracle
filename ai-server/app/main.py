"""TRY-CATCH AI 서버 (FastAPI). Spring 서버만 호출하며, X-Internal-Token 헤더로 내부 인증한다."""
import hmac
import logging
from typing import Literal

import anthropic
import openai
import pymysql
from fastapi import BackgroundTasks, Depends, FastAPI, Header, HTTPException, Request
from fastapi.responses import JSONResponse
from pydantic import BaseModel, Field

from . import chat, programs, recommend
from .config import INTERNAL_AI_TOKEN

logging.basicConfig(level=logging.INFO)
log = logging.getLogger("trycatch-ai")
app = FastAPI(title="TRY-CATCH AI", version="0.2.0")


@app.exception_handler(openai.OpenAIError)
@app.exception_handler(anthropic.AnthropicError)
@app.exception_handler(pymysql.Error)
async def upstream_error(request: Request, exc: Exception):
    """외부 의존성(OpenAI·Claude·TiDB) 장애는 503으로 통일 → Spring은 기존 화면으로 대체."""
    log.exception("upstream failure on %s", request.url.path)
    return JSONResponse(status_code=503, content={"detail": f"upstream unavailable: {type(exc).__name__}"})


def internal_only(x_internal_token: str = Header(default="")):
    if not hmac.compare_digest(x_internal_token, INTERNAL_AI_TOKEN):
        raise HTTPException(status_code=401, detail="invalid internal token")


@app.get("/health")
def health():
    return {"status": "ok"}


@app.post("/index/programs", status_code=202, dependencies=[Depends(internal_only)])
def reindex_all(background: BackgroundTasks):
    """전체 공고 색인(변경분만 임베딩). 오래 걸릴 수 있어 백그라운드로 실행하고 바로 202 응답."""
    background.add_task(_reindex_logged)
    return {"status": "accepted"}


def _reindex_logged():
    try:
        log.info("reindex done: %s", programs.reindex())
    except Exception:
        log.exception("reindex failed")


@app.post("/index/programs/{program_id}", dependencies=[Depends(internal_only)])
def reindex_one(program_id: int):
    """공고 등록/수정 시 Spring이 호출(1건이라 동기 처리)."""
    return programs.reindex(program_id)


@app.get("/recommend/{member_id}", dependencies=[Depends(internal_only)])
def recommend_programs(member_id: int, refresh: bool = False):
    try:
        return recommend.recommend(member_id, use_cache=not refresh)
    except LookupError:
        raise HTTPException(status_code=404, detail="member not found")


class Turn(BaseModel):
    role: Literal["user", "assistant"]
    content: str = Field(max_length=2000)


class ChatRequest(BaseModel):
    question: str = Field(min_length=1, max_length=500)
    history: list[Turn] = Field(default_factory=list, max_length=10)


@app.post("/chat", dependencies=[Depends(internal_only)])
def chat_programs(req: ChatRequest):
    return chat.answer(req.question, [t.model_dump() for t in req.history])
