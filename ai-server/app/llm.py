"""Claude 호출 공통 함수.

- 모델 claude-opus-5-5, adaptive thinking(이 모델은 항상 켜짐), effort 명시
- server-side fallback: 안전 분류기가 거절하면 API가 같은 요청을 대체 모델로 다시 실행
- 구조화 출력(JSON Schema)으로 응답 형식을 강제 → Spring이 그대로 파싱
- stop_reason == "refusal" 이면 예외 대신 None 반환 → 호출부에서 기본 문구로 대체
"""
import json
import logging

import anthropic

from .config import ANTHROPIC_FAST_MODEL, ANTHROPIC_MODEL

log = logging.getLogger("trycatch-ai.llm")
_client = anthropic.Anthropic(timeout=22.0, max_retries=1)  # Spring(30초)이 포기한 뒤에도 재시도하며 비용 쓰지 않도록  # ANTHROPIC_API_KEY 환경변수 사용


def ask_json(system: str, user: str, schema: dict, effort: str = "medium", max_tokens: int = 4000) -> dict | None:
    resp = _client.beta.messages.create(
        model=ANTHROPIC_MODEL,
        max_tokens=max_tokens,
        betas=["server-side-fallback-2026-07-01"],
        fallbacks="default",
        thinking={"type": "adaptive"},
        output_config={
            "effort": effort,
            "format": {"type": "json_schema", "schema": schema},
        },
        system=system,
        messages=[{"role": "user", "content": user}],
    )
    return _to_json(resp)


def ask_fast_json(system: str, user: str, schema: dict) -> dict | None:
    """짧은 추출용 빠른 모델 호출. 늦거나 실패하면 호출부가 조건 없이 진행하므로 재시도하지 않는다.
    5초: 답변 생성(22초)과 합쳐도 Spring이 기다리는 30초 안에 끝나야 한다.
    (Haiku는 server-side fallback을 지원하지 않아 넣지 않음)"""
    resp = _client.with_options(timeout=5.0, max_retries=0).messages.create(
        model=ANTHROPIC_FAST_MODEL,
        max_tokens=2000,
        output_config={"effort": "medium", "format": {"type": "json_schema", "schema": schema}},
        system=system,
        messages=[{"role": "user", "content": user}],
    )
    return _to_json(resp)


def _to_json(resp) -> dict | None:
    if resp.stop_reason == "refusal":
        log.warning("refusal: %s", getattr(resp, "stop_details", None))
        return None
    if resp.stop_reason == "max_tokens":
        log.warning("max_tokens reached (request_id=%s)", resp._request_id)
        return None
    text = next((b.text for b in resp.content if b.type == "text"), None)
    if text is None:
        return None
    try:
        return json.loads(text)
    except ValueError:  # 처리 안 하면 500(upstream 503 핸들러 밖) → 호출부 기본 문구로 대체
        log.warning("invalid JSON from model (request_id=%s)", resp._request_id)
        return None
