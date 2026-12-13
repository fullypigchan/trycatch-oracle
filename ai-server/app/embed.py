"""OpenAI 임베딩 (Claude API에는 임베딩 엔드포인트가 없어 OpenAI를 사용)."""
from openai import OpenAI

from .config import EMBED_MODEL

_client = OpenAI(timeout=8.0, max_retries=1)  # Spring 읽기 타임아웃 30초 안에 끝나도록  # OPENAI_API_KEY 환경변수 사용


def embed(texts: list[str]) -> list[list[float]]:
    resp = _client.embeddings.create(model=EMBED_MODEL, input=texts)
    return [d.embedding for d in resp.data]


def embed_one(text: str) -> list[float]:
    return embed([text])[0]
