"""검색(Retrieval) 평가: 질문별 정답 공고가 top-k 안에 들어오는지, 거리 분포는 어떤지 측정.
Claude는 부르지 않음(임베딩 비용만 발생, 수 원 수준).  실행: bash run-local.sh eval
"""
import statistics

from app import programs
from app.config import RAG_GATE_DISTANCE as RAG_MAX_DISTANCE
from app.db import connect
from app.embed import embed

# (질문, 정답 공고 id 집합) — 모집중 공고 기준. 정답이 빈 집합이면 '관련 공고 없음'이 정답.
CASES = [
    ("서울에서 하는 백엔드 체험 있어?", {1, 2}),
    ("디자인 쪽 인턴 전환되는 프로그램 알려줘", {17}),
    ("Spring 써보는 하루짜리 체험", {1}),
    ("React 프론트엔드 정규직 전환", {3}),
    ("화장품 연구원 되고 싶어", {11}),
    ("물류 데이터 분석 일 해보고 싶어요", {14}),
    ("인천 물류센터 체험", {13}),
    ("재택으로 할 수 있는 데이터 엔지니어", {22}),
    ("LLM 프롬프트 엔지니어링 해보고 싶어", {23}),
    ("공기업 체험 있나요", {25, 26}),
    ("대전에서 하는 개발 인턴", {26}),
    ("SNS 숏폼 마케팅 인턴", {20}),
    ("광고 운영 실습 해볼 수 있는 곳", {19}),
    ("외식 매장 관리자", {8}),
    ("요리 메뉴 개발 체험", {7}),
    ("UX 포트폴리오 피드백 받고 싶어", {16}),
    ("뷰티 콘텐츠 마케터", {10}),
    # 무관 질문
    ("오늘 날씨 어때?", set()),
    ("파이썬 리스트 정렬하는 법", set()),
    ("점심 메뉴 추천해줘", set()),
]


def run(k: int = 6):
    vecs = embed([q for q, _ in CASES])
    hit, rel_d, irr_d, rows = 0, [], [], []
    n_rel = sum(1 for _, g in CASES if g)
    ctx = connect(); conn = ctx.__enter__(); cur = conn.cursor()  # ctx 참조 유지(GC 시 연결 닫힘 방지)
    for (q, gold), v in zip(CASES, vecs):
        res = programs.search(cur, v, k=k)
        ids = [r["id"] for r in res]
        top = res[0]["distance"] if res else None
        if gold:
            ok = bool(gold & set(ids))
            hit += ok
            for r in res:
                if r["id"] in gold:
                    rel_d.append(r["distance"])
            rank = next((i + 1 for i, x in enumerate(ids) if x in gold), None)
            pass_thr = res[0]["distance"] <= RAG_MAX_DISTANCE  # 게이트 통과 여부
            rows.append(f"{'OK ' if ok and pass_thr else 'MISS'} rank={rank} top_d={top:.3f}  {q}  → {ids}")
        else:
            irr_d.append(top)
            rows.append(f"{'OK ' if top > RAG_MAX_DISTANCE else 'LEAK'} top_d={top:.3f}  {q}")
    print("\n".join(rows))
    print(f"\nrecall@{k}: {hit}/{n_rel} = {hit / n_rel:.0%}")
    print(f"정답 공고 거리: min {min(rel_d):.3f} / median {statistics.median(rel_d):.3f} / max {max(rel_d):.3f}")
    print(f"무관 질문 top1 거리: min {min(irr_d):.3f} / max {max(irr_d):.3f}   (현재 임계값 {RAG_MAX_DISTANCE})")


if __name__ == "__main__":
    run()
