"""
Unit tests for app/programs.py pure functions.
No DB, no network, no LLM calls.
"""
import pytest


# ---------------------------------------------------------------------------
# strip_html
# ---------------------------------------------------------------------------

from app.programs import strip_html


def test_strip_html_removes_tags():
    assert strip_html("<p>Hello <b>world</b></p>") == "Hello world"


def test_strip_html_none_returns_empty_string():
    assert strip_html(None) == ""


def test_strip_html_collapses_whitespace():
    assert strip_html("<p>  foo  <br/>  bar  </p>") == "foo bar"


def test_strip_html_decodes_html_entities():
    assert strip_html("&lt;tag&gt;") == "<tag>"


def test_strip_html_plain_text_unchanged():
    result = strip_html("plain text")
    assert result == "plain text"


# ---------------------------------------------------------------------------
# escape
# ---------------------------------------------------------------------------

from app.programs import escape


def test_escape_replaces_angle_brackets():
    result = escape("<script>alert(1)</script>")
    assert "<" not in result
    assert ">" not in result


def test_escape_safe_string_unchanged():
    assert escape("hello world") == "hello world"


def test_escape_mixed_content():
    result = escape("foo <bar> baz")
    assert "‹bar›" in result


# ---------------------------------------------------------------------------
# as_xml
# ---------------------------------------------------------------------------

from app.programs import as_xml


def test_as_xml_wraps_each_row():
    rows = [
        {"id": 1, "content": "first program"},
        {"id": 2, "content": "second program"},
    ]
    xml = as_xml(rows)
    assert '<program id="1">' in xml
    assert '<program id="2">' in xml


def test_as_xml_clips_content_to_limit():
    rows = [{"id": 1, "content": "A" * 2000}]
    xml = as_xml(rows, limit=100)
    # Content inside the tag should be at most 100 chars
    inner = xml.split('<program id="1">')[1].split("</program>")[0].strip()
    assert len(inner) <= 100


def test_as_xml_escapes_angle_brackets_in_content():
    rows = [{"id": 1, "content": "<injection>"}]
    xml = as_xml(rows)
    assert "<injection>" not in xml


# ---------------------------------------------------------------------------
# to_document
# ---------------------------------------------------------------------------

from app.programs import to_document


def test_to_document_includes_all_fields():
    p = {
        "title": "AI 체험 인턴십",
        "company": "테크 주식회사",
        "job": "백엔드",
        "jobs": "IT·인터넷",
        "steps": "기획,개발",
        "level": "2",
        "locals": "서울",
        "work_days": "주5일",
        "work_hours": "9to6",
        "start_date": "2025-01-01",
        "end_date": "2025-03-31",
        "deadline": "2024-12-31",
        "description": "<p>환영합니다</p>",
    }
    doc = to_document(p)
    assert "AI 체험 인턴십" in doc
    assert "테크 주식회사" in doc
    assert "백엔드" in doc
    assert "서울" in doc
    assert "환영합니다" in doc  # HTML stripped


def test_to_document_handles_none_optional_fields():
    p = {
        "title": "최소 공고",
        "company": "회사",
        "job": None,
        "jobs": None,
        "steps": None,
        "level": None,
        "locals": None,
        "work_days": None,
        "work_hours": None,
        "start_date": None,
        "end_date": None,
        "deadline": None,
        "description": None,
    }
    doc = to_document(p)
    # Should not raise and should not contain the word "None"
    assert "None" not in doc
    assert "최소 공고" in doc
