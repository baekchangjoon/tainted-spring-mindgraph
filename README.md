# mindgraph-service

일기 본문에서 규칙 기반 결정론 그래프를 추출하여 PostgreSQL에 저장하고 Redis에 캐싱하는 마이크로서비스.

전체 시스템: [tainted-spring-msa](https://github.com/baekchangjoon/tainted-spring-msa)

---

## 역할

1. Kafka `diary.created` 이벤트 소비
2. OpenFeign을 통해 diary-service에서 일기 본문 복호화 조회
3. 규칙 기반 결정론 알고리즘으로 그래프 추출
   - 노드: `STRESSOR` / `SUPPORTER` / `COPING_MECHANISM` / `EMOTION`
   - 링크: `TRIGGERS` / `MITIGATES` / `ASSOCIATED_WITH`
4. PostgreSQL(`mindgraph` DB)에 그래프 저장
5. 최신 그래프를 Redis(index 1)에 캐시
6. Kafka `graph.updated` 이벤트 발행

---

## 기술 스택

| 항목 | 내용 |
|------|------|
| Language | Java 11 |
| Framework | Spring Boot **2.7.18** (레거시 LTS) |
| HTTP Client | OpenFeign (spring-cloud-openfeign) |
| Database | PostgreSQL (`mindgraph`) |
| Cache | Redis (index 1) |
| Messaging | Apache Kafka |
| API Docs | springdoc-openapi 1.x |
| Error Format | RFC 7807 (수동 구현, Boot 2.7) |
| Test | Testcontainers (Postgres + Kafka + Redis) + RestAssured |
| Port | 8083 |

> **레거시 주의**: Spring Boot 2.7 기준으로 `javax.*` 네임스페이스를 사용하며,  
> springdoc 1.x 및 수동 RFC 7807 구현을 포함합니다.

---

## 빌드 & 테스트

> Docker가 실행 중이어야 합니다 (Testcontainers가 Postgres, Kafka, Redis 컨테이너를 자동으로 시작합니다).

```bash
# Java 11 환경 설정 (macOS)
export JAVA_HOME=$(/usr/libexec/java_home -v 11)

# 빌드 및 전체 테스트 실행
mvn verify
```

통합 테스트 5개가 포함되며, Feign 스텁을 통해 외부 서비스 의존성을 격리합니다.

---

## 주요 API

내부 서비스 간 통신용 API입니다.

| Method | Path | 설명 |
|--------|------|------|
| `GET` | `/internal/graphs/user/{userId}` | 특정 사용자의 최신 그래프 조회 |
| `GET` | `/internal/graphs/diary/{diaryId}` | 특정 일기의 그래프 조회 |

OpenAPI 문서: `http://localhost:8083/swagger-ui.html`

---

## 이벤트

### 소비 (Consume)

| 토픽 | 설명 |
|------|------|
| `diary.created` | 새 일기 생성 시 그래프 추출 트리거 |

### 발행 (Produce)

| 토픽 | 페이로드 | 설명 |
|------|----------|------|
| `graph.updated` | `{eventId, userId, diaryId, nodeCount, occurredAt}` | 그래프 추출 완료 시 발행 |

---

## Docker

```bash
# 이미지 빌드
docker build -t tainted-spring/mindgraph:0.1.0 .

# 단독 실행 (Kafka, PostgreSQL, Redis가 별도로 필요)
docker run -p 8083:8083 tainted-spring/mindgraph:0.1.0
```

전체 MSA 스택 실행은 [tainted-spring-msa](https://github.com/baekchangjoon/tainted-spring-msa)의 `docker-compose.yml`을 사용하세요.

---

## 라이선스

[MIT License](LICENSE) © 2026 baekchangjoon
