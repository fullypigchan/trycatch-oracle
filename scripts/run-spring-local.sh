#!/bin/bash
# TRY-CATCH Spring 앱을 로컬(10000)에서 TiDB + 로컬 AI 서버(8100)와 연결해 실행 (비밀값 출력 없음)
# 사용: bash ~/Desktop/gb/trycatch-oracle/scripts/run-spring-local.sh
set -euo pipefail
set -a; source ~/Desktop/gb/trycatch-secrets.env; set +a
export AI_BASE_URL=${AI_BASE_URL:-http://127.0.0.1:8100}
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
cd ~/Desktop/gb/trycatch-oracle
exec sh ./gradlew bootRun -q
