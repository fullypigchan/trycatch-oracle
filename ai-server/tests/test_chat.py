"""
Unit tests for chat.py helper logic.
No DB, no LLM API calls.
"""
import pytest


# ---------------------------------------------------------------------------
# _search_text: enriches current question with up to 2 prior user messages
# ---------------------------------------------------------------------------

# Import the private function directly for unit testing
from app.chat import _search_text, NO_MATCH


def test_search_text_no_history_returns_question():
    result = _search_text("백엔드 채용 있나요?", [])
    assert "백엔드 채용 있나요?" in result


def test_search_text_includes_last_two_user_messages():
    history = [
        {"role": "user", "content": "서울 공고 보여줘"},
        {"role": "assistant", "content": "서울 공고는 ..."},
        {"role": "user", "content": "마감일 언제야?"},
        {"role": "assistant", "content": "마감일은 ..."},
    ]
    result = _search_text("지원 방법은?", history)
    assert "서울 공고 보여줘" in result
    assert "마감일 언제야?" in result
    assert "지원 방법은?" in result


def test_search_text_clips_prev_messages_to_100_chars():
    long_msg = "A" * 200
    history = [{"role": "user", "content": long_msg}]
    result = _search_text("질문", history)
    # The previous message should be clipped to 100 chars
    assert long_msg not in result
    assert long_msg[:100] in result


def test_search_text_ignores_assistant_messages_in_prev():
    history = [
        {"role": "assistant", "content": "어시스턴트 응답"},
        {"role": "user", "content": "유저 질문"},
    ]
    result = _search_text("후속 질문", history)
    assert "어시스턴트 응답" not in result
    assert "유저 질문" in result


# ---------------------------------------------------------------------------
# answer: RAG gate filtering (gate > threshold → no LLM call)
# ---------------------------------------------------------------------------

from unittest.mock import patch, MagicMock


def test_answer_returns_no_match_when_gate_distance_exceeded(monkeypatch):
    """When top-1 distance > RAG_GATE_DISTANCE, answer returns NO_MATCH without calling LLM."""
    # Stub embed_one to return a dummy vector
    monkeypatch.setattr("app.chat.embed_one", lambda q: [0.0] * 3)
    monkeypatch.setattr("app.chat.conditions.extract", lambda q, h: None)

    # Stub programs.search to return a hit whose distance exceeds the gate
    high_distance_hit = {"id": 1, "distance": 999.0, "title": "X", "company": "Y", "content": "Z"}
    monkeypatch.setattr("app.chat.programs", MagicMock(
        search=lambda cur, vec, k, cond=None: [high_distance_hit],
        escape=lambda s: s,
        as_xml=lambda rows: "",
    ))

    # Stub DB connect so no real connection is made
    mock_conn = MagicMock()
    mock_conn.__enter__ = lambda s: mock_conn
    mock_conn.__exit__ = MagicMock(return_value=False)
    mock_conn.cursor.return_value.__enter__ = lambda s: MagicMock()
    mock_conn.cursor.return_value.__exit__ = MagicMock(return_value=False)
    monkeypatch.setattr("app.chat.connect", lambda: mock_conn)

    from app import chat
    result = chat.answer("무관한 질문")

    assert result["answer"] == NO_MATCH
    assert result["sources"] == []


def test_answer_returns_no_match_when_no_hits(monkeypatch):
    """When vector search returns empty results, answer returns NO_MATCH."""
    monkeypatch.setattr("app.chat.embed_one", lambda q: [0.0] * 3)
    monkeypatch.setattr("app.chat.conditions.extract", lambda q, h: None)
    monkeypatch.setattr("app.chat.programs", MagicMock(
        search=lambda cur, vec, k, cond=None: [],
    ))

    mock_conn = MagicMock()
    mock_conn.__enter__ = lambda s: mock_conn
    mock_conn.__exit__ = MagicMock(return_value=False)
    mock_conn.cursor.return_value.__enter__ = lambda s: MagicMock()
    mock_conn.cursor.return_value.__exit__ = MagicMock(return_value=False)
    monkeypatch.setattr("app.chat.connect", lambda: mock_conn)

    from app import chat
    result = chat.answer("어떤 질문이든")

    assert result["answer"] == NO_MATCH
