#!/bin/bash
# 로컬 실행: secrets 파일을 환경변수로 올리고 uvicorn 실행 (키 값은 출력하지 않음)
# 사용: bash ~/Desktop/gb/trycatch-ai/run-local.sh            → 서버 실행 (127.0.0.1:8100)
#       bash ~/Desktop/gb/trycatch-ai/run-local.sh schema     → AI 벡터 테이블 생성
#       bash ~/Desktop/gb/trycatch-ai/run-local.sh smoke      → 색인 + 추천 + 상담봇 실호출 테스트
set -euo pipefail
cd "$(dirname "$0")"
S=~/Desktop/gb/trycatch-secrets.env
grep -q '^INTERNAL_AI_TOKEN=' "$S" || printf '\nINTERNAL_AI_TOKEN=%s\n' "$(openssl rand -hex 32)" >> "$S"
set -a; source "$S"; set +a

case "${1:-serve}" in
  schema)
    MYSQL_PWD="$TIDB_PASSWORD" mysql -h "$TIDB_HOST" -P "$TIDB_PORT" -u "$TIDB_USER" \
      --ssl-mode=VERIFY_IDENTITY --ssl-ca=/etc/ssl/cert.pem trycatch < sql/ai_schema.sql
    echo "schema OK" ;;
  eval) .venv/bin/python -m scripts.eval_retrieval ;;
  smoke-cache) .venv/bin/python -m scripts.smoke_cache ;;
  smoke)
    .venv/bin/python -m scripts.smoke ;;
  serve)
    exec .venv/bin/python -m uvicorn app.main:app --host 127.0.0.1 --port 8100 ;;
esac
