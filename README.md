# 🎯 TRY-CATCH — AWS 배포본

체험 기반 취업 플랫폼 TRY-CATCH를 AWS EC2에 배포하기 위해 정리한 레포입니다. 배포 환경에 맞게 설정(yaml)과 정적 리소스 경로를 조정했습니다.

| | |
| --- | --- |
| **구성** | Spring Boot 3.5 (Java 17) · MySQL 8.0 · AWS EC2 |
| **원본** | [back](https://github.com/fullypigchan/back) (팀 레포 [gb-team-try-catch/back](https://github.com/gb-team-try-catch/back)) |

```
Client ─HTTP─▶ EC2 (Spring Boot :10000) ─SQL─▶ MySQL 8.0
```
