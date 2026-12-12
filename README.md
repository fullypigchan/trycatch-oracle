# 🎯 TRY-CATCH — Oracle Cloud 배포본 + AI(RAG)

체험 기반 취업 플랫폼 TRY-CATCH를 **무료 인프라(Oracle Cloud Always Free + TiDB Cloud)** 로 배포하기 위해 정리한 레포입니다.
배포 환경에 맞게 설정을 환경변수화하고, **AI 맞춤 공고 추천**과 **체험 공고 RAG 상담봇**을 추가했습니다.

**🔗 Live: https://54-253-176-155.sslip.io** (데모 계정은 포트폴리오(노션)에 안내)

> Oracle Always Free(오사카) A1·AMD 용량이 계속 부족해, 같은 docker-compose를 AWS 무료 플랜 계정의 기존 t4g.small(ARM)에 함께 올려 운영 중입니다.
> 이미지는 로컬(arm64)에서 빌드해 전달하고, Spring 힙은 `JAVA_OPTS`(-Xmx320m)로 낮춰 2GB 서버를 나눠 씁니다. Oracle 자리가 나면 그대로 옮길 수 있습니다.

| | |
| --- | --- |
| **구성** | Spring Boot 3.5 (Java 17) · MyBatis · TiDB Cloud Starter (MySQL 호환, Vector Search) · Oracle Cloud A1 (ARM) |
| **AI** | FastAPI · Claude (`claude-opus-5-5`) · OpenAI `text-embedding-3-small` · TiDB `VECTOR(1536)` |
| **원본** | [back](https://github.com/fullypigchan/back) (팀 레포 [gb-team-try-catch/back](https://github.com/gb-team-try-catch/back)) |

```
Browser ─▶ Spring Boot :10000 ──SQL(TLS)──▶ TiDB Cloud (MySQL 호환 + VECTOR)
                │                                   ▲
                └─ X-Internal-Token ─▶ FastAPI AI ──┘  (임베딩 검색)
                                         └─▶ Claude API (답변·추천 이유 생성)
```

## AI 기능

| 기능 | 화면 | 동작 |
| --- | --- | --- |
| 맞춤 공고 추천 | 마이페이지 "딱! 맞는 원픽 공고" | 지원·스크랩·최근 본 공고·기술블로그 태그로 프로필 임베딩 → 모집중 공고 벡터 검색 → Claude가 후보 안에서만 3개 선택 + 추천 이유. 결과 캐시, 실패 시 기존 인기 공고 |
| 체험 공고 상담봇 | 우하단 챗봇 | 질문 임베딩 → TiDB 벡터 검색 → 검색된 공고만 근거로 Claude 답변 + 출처 공고 링크. 후속 질문 지원, 세션당 시간당 20회 제한 |
| 색인 갱신 | 기업 공고 등록/수정 | Spring이 비동기로 AI 서버에 재색인 요청 (내용 해시가 바뀐 공고만 임베딩) |

- 관련 코드: `service/ai/AiClient`, `controller/ai/AiApiController`, `static/js/skill-log/chat-bot.js`, `static/js/mypage/main/ai-onepick.js`
- AI 서버 장애 시 화면은 기존 기능으로 동작(Optional/204/503 처리), AI 응답은 이스케이프 후 렌더링(XSS 방지)

## 설정

`application.yaml`에는 비밀값이 없고 모두 환경변수로 주입합니다.

| 환경변수 | 용도 |
| --- | --- |
| `TIDB_HOST`, `TIDB_PORT`, `TIDB_USER`, `TIDB_PASSWORD`, `TIDB_DB` | TiDB Cloud 접속 (`sslMode=VERIFY_IDENTITY`) |
| `AI_BASE_URL`, `INTERNAL_AI_TOKEN` | AI 서버 주소 · 내부 인증 토큰 (없으면 AI 기능만 꺼지고 앱은 정상 동작) |
| `MAIL_USERNAME`, `MAIL_PASSWORD`, `SOLAPI_API_KEY`, `SOLAPI_API_SECRET` | 메일 · 문자 인증 |
