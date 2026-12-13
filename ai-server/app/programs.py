"""체험 공고 → 임베딩 문서 만들기 / 색인 / 벡터 검색."""
import hashlib
import html
import re
from datetime import date

from .db import connect, to_vec
from .embed import embed

_PROGRAM_SQL = """
SELECT p.id, p.experience_program_title AS title, p.experience_program_description AS description,
       p.experience_program_job AS job, p.experience_program_level AS level,
       p.experience_program_status AS status, p.experience_program_deadline AS deadline,
       p.experience_program_start_date AS start_date, p.experience_program_end_date AS end_date,
       p.experience_program_work_days AS work_days, p.experience_program_work_hours AS work_hours,
       c.corp_company_name AS company,
       (SELECT GROUP_CONCAT(sc.experience_program_category_name ORDER BY sc.id)
          FROM tbl_experience_program_step_category_rel r
          JOIN tbl_experience_program_step_category sc ON sc.id = r.experience_program_step_category_id
         WHERE r.experience_program_id = p.id) AS steps,
       (SELECT GROUP_CONCAT(jc.experience_program_category_name ORDER BY jc.id)
          FROM tbl_experience_program_job_category_rel r
          JOIN tbl_experience_program_job_category jc ON jc.id = r.experience_program_job_category_id
         WHERE r.experience_program_id = p.id) AS jobs,
       (SELECT GROUP_CONCAT(lc.experience_program_category_name ORDER BY lc.id)
          FROM tbl_experience_program_local_category_rel r
          JOIN tbl_experience_program_local_category lc ON lc.id = r.experience_program_local_category_id
         WHERE r.experience_program_id = p.id) AS locals
  FROM tbl_experience_program p
  JOIN tbl_corp c ON c.id = p.corp_id
"""


def strip_html(s: str | None) -> str:
    s = re.sub(r"<[^>]+>", " ", s or "")
    return re.sub(r"\s+", " ", html.unescape(s)).strip()


def escape(s: str) -> str:
    """프롬프트에 넣는 사용자 입력 데이터가 태그 경계를 깨지 못하게 꺾쇠를 치환."""
    return s.replace("<", "‹").replace(">", "›")


def as_xml(rows: list[dict], limit: int = 1500) -> str:
    """검색 결과를 <program id=..> 블록으로 감싼다(데이터/지시 구분 → 프롬프트 인젝션 완화)."""
    return "\n".join(f'<program id="{r["id"]}">\n{escape(r["content"][:limit])}\n</program>' for r in rows)


def to_document(p: dict) -> str:
    return "\n".join([
        f"공고명: {p['title']}",
        f"기업: {p['company']}",
        f"직무: {p['job'] or ''} / 직무분류: {p['jobs'] or ''}",
        f"단계: {p['steps'] or ''} (레벨 {p['level'] or '-'})",
        f"지역: {p['locals'] or ''}",
        f"근무: {p['work_days'] or ''} {p['work_hours'] or ''}",
        # 기업 화면에서 등록한 공고는 start/end_date가 NULL → 'None'이 문서에 들어가지 않게 처리
        f"기간: {p['start_date'] or '-'} ~ {p['end_date'] or '-'}, 마감 {p['deadline'] or '-'}",
        f"내용: {strip_html(p['description'])[:1500]}",
    ])


def fetch_programs(cur, program_id: int | None = None) -> list[dict]:
    if program_id is None:
        cur.execute(_PROGRAM_SQL + " WHERE p.experience_program_status <> 'draft'")
    else:
        cur.execute(_PROGRAM_SQL + " WHERE p.id = %s", (program_id,))
    return cur.fetchall()


def reindex(program_id: int | None = None) -> dict:
    """변경된 공고만 다시 임베딩한다(content_hash 비교)."""
    with connect() as conn, conn.cursor() as cur:
        docs = {p["id"]: to_document(p) for p in fetch_programs(cur, program_id)}
        hashes = {pid: hashlib.sha256(d.encode()).hexdigest() for pid, d in docs.items()}
        cur.execute("SELECT experience_program_id, content_hash FROM tbl_ai_program_embedding")
        existing = {r["experience_program_id"]: r["content_hash"] for r in cur.fetchall()}
        todo = [pid for pid in docs if existing.get(pid) != hashes[pid]]

        for i in range(0, len(todo), 64):
            batch = todo[i:i + 64]
            vecs = embed([docs[pid] for pid in batch])
            cur.executemany(
                """INSERT INTO tbl_ai_program_embedding (experience_program_id, content, content_hash, embedding)
                   VALUES (%s, %s, %s, %s)
                   ON DUPLICATE KEY UPDATE content=VALUES(content), content_hash=VALUES(content_hash),
                                           embedding=VALUES(embedding)""",
                [(pid, docs[pid], hashes[pid], to_vec(v)) for pid, v in zip(batch, vecs)],
            )
    return {"total": len(docs), "embedded": len(todo)}


def catalog_version(cur) -> str:
    """모집중 공고 구성이 바뀌면 값이 바뀜 → 추천 캐시 키에 포함."""
    cur.execute("""SELECT COUNT(*) n, MAX(GREATEST(p.updated_datetime, e.updated_datetime)) t
                     FROM tbl_experience_program p JOIN tbl_ai_program_embedding e ON e.experience_program_id = p.id
                    WHERE p.experience_program_status = 'recruiting' AND p.experience_program_deadline >= CURDATE()""")
    r = cur.fetchone()
    return f"{r['n']}|{r['t']}|{date.today()}"


def search(cur, query_vec: list[float], k: int = 5, only_recruiting: bool = True,
           exclude_ids: list[int] | None = None) -> list[dict]:
    """코사인 거리 오름차순 top-k. 데이터가 수십~수백 건이라 인덱스 없이 전체 스캔."""
    where = ["1=1"]
    params: list = [to_vec(query_vec)]
    if only_recruiting:
        where.append("p.experience_program_status = 'recruiting' AND p.experience_program_deadline >= CURDATE()")
    if exclude_ids:
        where.append(f"e.experience_program_id NOT IN ({','.join(['%s'] * len(exclude_ids))})")
        params += exclude_ids
    params.append(k)
    sql = f"""
        SELECT e.experience_program_id AS id, p.experience_program_title AS title,
               c.corp_company_name AS company, p.experience_program_deadline AS deadline,
               e.content, VEC_COSINE_DISTANCE(e.embedding, %s) AS distance
          FROM tbl_ai_program_embedding e
          JOIN tbl_experience_program p ON p.id = e.experience_program_id
          JOIN tbl_corp c ON c.id = p.corp_id
         WHERE {' AND '.join(where)}
         ORDER BY distance
         LIMIT %s"""
    cur.execute(sql, params)
    return cur.fetchall()
