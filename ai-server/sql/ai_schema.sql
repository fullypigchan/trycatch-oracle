-- TRY-CATCH AI 기능용 벡터 테이블 (TiDB Cloud 내장 Vector Search)
-- 공고 1건 = 문서 1개. content는 임베딩에 넣은 원문(디버깅/근거 표시용).
CREATE TABLE IF NOT EXISTS tbl_ai_program_embedding (
    experience_program_id BIGINT UNSIGNED PRIMARY KEY,
    content               TEXT NOT NULL,
    content_hash          CHAR(64) NOT NULL,
    embedding             VECTOR(1536) NOT NULL,
    updated_datetime      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- 추천 결과 캐시: 같은 회원에게 매번 Claude를 부르지 않도록 (프로필 해시가 같으면 재사용)
CREATE TABLE IF NOT EXISTS tbl_ai_recommend_cache (
    member_id        BIGINT UNSIGNED PRIMARY KEY,
    profile_hash     CHAR(64) NOT NULL,
    result_json      JSON NOT NULL,
    created_datetime DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
