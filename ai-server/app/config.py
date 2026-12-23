"""환경변수 설정. 비밀값은 코드/레포에 두지 않고 환경변수로만 주입한다."""
import os

ANTHROPIC_MODEL = os.getenv("ANTHROPIC_MODEL", "claude-opus-5-5")
ANTHROPIC_FAST_MODEL = os.getenv("ANTHROPIC_FAST_MODEL", "claude-haiku-5-5")  # 질문에서 검색 조건을 뽑는 용도
EMBED_MODEL = os.getenv("EMBED_MODEL", "text-embedding-3-small")
EMBED_DIM = 1536

TIDB = dict(
    host=os.environ["TIDB_HOST"],
    port=int(os.getenv("TIDB_PORT", "4000")),
    user=os.environ["TIDB_USER"],
    password=os.environ["TIDB_PASSWORD"],
    database=os.getenv("TIDB_DB", "trycatch"),
)
# TiDB Cloud는 TLS 필수. macOS는 /etc/ssl/cert.pem, Ubuntu는 /etc/ssl/certs/ca-certificates.crt
TIDB_CA = os.getenv(
    "TIDB_CA",
    "/etc/ssl/cert.pem" if os.path.exists("/etc/ssl/cert.pem") else "/etc/ssl/certs/ca-certificates.crt",
)

INTERNAL_AI_TOKEN = os.environ.get("INTERNAL_AI_TOKEN", "")
if len(INTERNAL_AI_TOKEN) < 32:  # 빈 값이면 hmac 비교가 무조건 통과하므로 기동 자체를 막는다
    raise RuntimeError("INTERNAL_AI_TOKEN must be set (>= 32 chars)")

# RAG 게이트: top-1 코사인 거리(0=동일)가 이보다 멀면 무관 질문으로 보고 Claude를 부르지 않음.
# 평가 세트 기준 정답 공고 최대 0.683 / 무관 질문 0.660~0.823 → 한 값으로는 못 가르므로
# 게이트는 느슨하게 두고 최종 관련성 판단은 Claude에 맡긴다.
RAG_GATE_DISTANCE = float(os.getenv("RAG_GATE_DISTANCE", "0.72"))
