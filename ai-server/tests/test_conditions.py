"""검색 조건 추출·적용 테스트. DB와 AI를 부르지 않는다."""
from datetime import date
from unittest.mock import MagicMock

import anthropic
import pytest

from app import chat, conditions, programs

EMPTY = {"regions": [], "jobs": [], "steps": [], "deadline_after": None}


def test_two_jobs_must_both_match():
    sql, params = programs._filter_sql({**EMPTY, "jobs": ["공공·행정", "개발"]})
    assert sql.count("EXISTS") == 2 and " AND " in sql
    assert params == ["공공·행정", "개발"]


def test_two_steps_match_either():
    sql, params = programs._filter_sql({**EMPTY, "steps": ["체험→인턴", "체험→인턴→계약직"]})
    assert sql.count("EXISTS") == 1
    assert params == ["체험→인턴", "체험→인턴→계약직"]


def test_deadline_excludes_the_day_itself():
    sql, params = programs._filter_sql({**EMPTY, "deadline_after": date(2027, 1, 20)})
    assert sql == "p.experience_program_deadline > %s"
    assert params == [date(2027, 1, 20)]


def test_no_condition_makes_no_sql():
    assert programs._filter_sql(EMPTY) == ("", [])


def test_search_params_follow_placeholder_order():
    cur = MagicMock()
    cond = {"now": {**EMPTY, "jobs": ["디자인"]}, "previous": {**EMPTY, "steps": ["하루 체험"]}, "title_words": ["피그마"]}
    programs.search(cur, [0.0], k=6, cond=cond)
    sql, params = cur.execute.call_args[0]
    assert sql.count("%s") == len(params)
    assert params[1:] == ["피그마", "하루 체험", "디자인", 6]


def test_unknown_values_and_bad_date_are_dropped(monkeypatch):
    raw = {"regions": ["서울", "화성"], "jobs": ["개발"], "steps": [], "deadline_after": "2027-13-40"}
    monkeypatch.setattr(conditions, "ask_fast_json", lambda *a: {"now": raw, "previous": EMPTY, "title_words": [" Spring ", "a"]})
    out = conditions.extract("질문", [])
    assert out["now"] == {**EMPTY, "regions": ["서울"], "jobs": ["개발"]}
    assert out["title_words"] == ["Spring"]


def test_extract_returns_none_when_api_fails(monkeypatch):
    def fail(*args):
        raise anthropic.APIError("timeout")
    monkeypatch.setattr(conditions, "ask_fast_json", fail)
    assert conditions.extract("질문", []) is None


@pytest.mark.parametrize("jobs", [["개발"], ["개발", "디자인"]])
def test_answers_no_match_without_calling_claude_when_nothing_matches(monkeypatch, jobs):
    monkeypatch.setattr(chat, "embed_one", lambda q: [0.0])
    monkeypatch.setattr(chat, "connect", MagicMock())
    monkeypatch.setattr(chat.programs, "search", lambda cur, vec, k, cond=None: [] if cond else [{"id": 9, "distance": 0.1}])
    monkeypatch.setattr(chat, "ask_json", MagicMock(side_effect=AssertionError("Claude를 부르면 안 된다")))
    cond = {"now": {**EMPTY, "jobs": jobs}, "previous": EMPTY, "title_words": []}
    monkeypatch.setattr(chat.conditions, "extract", lambda q, h: cond)
    assert chat.answer("질문") == {"answer": chat.NO_MATCH, "sources": []}


def test_two_jobs_fall_back_to_either_job_and_keep_other_conditions(monkeypatch):
    calls = []

    def search(cur, vec, k, cond=None):
        calls.append(cond["now"])
        return [{"id": 3}] if cond["now"].get("any_job") else []

    monkeypatch.setattr(chat, "embed_one", lambda q: [0.0])
    monkeypatch.setattr(chat, "connect", MagicMock())
    monkeypatch.setattr(chat.programs, "search", search)
    now = {**EMPTY, "jobs": ["개발", "마케팅·광고"], "steps": ["체험→인턴"]}
    assert chat.find_programs("질문", [], {"now": now, "previous": EMPTY, "title_words": []}) == ([{"id": 3}], "any_job")
    assert calls[1] == {**now, "any_job": True}
    sql, params = programs._filter_sql(calls[1])
    assert sql.count("EXISTS") == 2 and params == ["체험→인턴", "개발", "마케팅·광고"]


def test_prompt_lists_every_selectable_value():
    for value in conditions.REGIONS + conditions.JOBS + conditions.STEPS:
        assert value in conditions._SYSTEM.split("[값 목록]")[1].split("[출력 형식]")[0]


@pytest.mark.parametrize("steps, expected", [
    (["체험→인턴"], ["체험→인턴", "체험→인턴→계약직"]),
    (["체험→인턴→계약직"], ["체험→인턴→계약직"]),
    (["하루 체험"], ["하루 체험"]),
])
def test_intern_includes_intern_to_contract(steps, expected):
    assert conditions._clean({**EMPTY, "steps": steps})["steps"] == expected
