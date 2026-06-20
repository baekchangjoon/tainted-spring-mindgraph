# KNOWN-LIMITATIONS (mindgraph · graph-rag Method 1 블랙박스)

graph-rag(도구 1 = graph-rag-builder, 도구 2 = test-generator)로 생성한 out-of-process
블랙박스 RestAssured 테스트 중, **순전히 생성기/탐색기의 알려진 한계 때문에** 실제 구동
대상(docker compose)에서 실패하는 케이스를 격리(quarantine)한 기록이다. **테스트를 약화시키지
않았다** — 격리 + 사유 문서화가 원칙이다. 격리 소스는 `quarantine/`에 원본 단언 그대로 보존한다.

## 요약

| 항목 | 값 |
|---|---|
| 탐색된 endpoint 수 | 2 (`GET /internal/graphs/diary/{diaryId}`, `GET /internal/graphs/user/{userId}`) |
| 생성된 시나리오(테스트) 수 | 5 (diary 3 + user 2) |
| GREEN(통과) | 4 |
| 격리(quarantined) | 1 |
| FAIL(미해결) | 0 |

## 격리된 테스트

### 1. `GraphByDiaryTest.s500_1` — captured-vs-replayed stale-seed 불일치

- **endpoint:** `GET /internal/graphs/diary/{diaryId}`
- **요청:** `GET /internal/graphs/diary/probe-diaryId-95558`
- **captured(탐색 시점) 기대:** `500 Internal Server Error`
- **replayed(compose 재생) 실제:** `404 Not Found`
- **격리 소스:** `quarantine/io/graphrag/generated/mindgraph/quarantine/GraphByDiaryStaleSeedQuarantineTest.java`

**근본 원인.** 도구 1 탐색 중 탐색기가 `graph_record` 테이블에
`(diary_id=probe-diaryId-95558, nodes_json="probe", links_json="probe", ...)` 행을 시드했다.
`nodes_json`/`links_json` 의 값 `"probe"` 는 유효한 JSON 배열이 아니므로, 그 diaryId 를 읽으면
`GraphService.getGraphByDiaryId` → `toMindGraph` 의 `objectMapper.readValue` 가 던지고
`IllegalStateException("corrupt stored graph ...")` 로 변환되어 **HTTP 500** 이 난다 — 탐색 시점엔
이 시드 행이 존재했으므로 정상적으로 500 이 캡처됐다.

그러나 이 시드는 **재생되지 않는다**: `graph.json` 의 해당 path 가 `requiredSeedIds: []` 로
기록되어 e2e 하니스가 compose DB 에 그 행을 다시 넣지 않는다. 신선한 compose `mindgraph` DB 에는
`probe-diaryId-95558` 행이 없으므로 `repository.findById` 가 비어
`GraphNotFoundException` → **404** 가 난다(실측 `curl` 으로 확인: 404).

즉 탐색용 throwaway Testcontainers DB 에만 존재하던 상태에 의존하는, 재생 불가한 시드 케이스다.
**서비스 버그가 아니라** 생성기 한계이며, 단언을 404 로 바꾸면 테스트를 약화시키는 것이므로 격리한다.

> 같은 endpoint 의 나머지 두 시나리오(`s404_1` = 존재하지 않는 diaryId → 404,
> `s404_2` = 빈 path-var → 404)는 시드에 의존하지 않으므로 GREEN 으로 유지한다.

## 커버리지 한계(정직한 기록 — 격리 아님)

mindgraph 의 실제 그래프 상태는 **Kafka `diary.created` 이벤트를 소비**해야만 생성된다
(`DiaryCreatedConsumer.onMessage` → `GraphService.handleDiaryCreated` → diary 서비스에서 본문
조회 → 추출 → postgres 저장 → Redis 캐시 → `graph.updated` 발행). 두 GET endpoint 의
"그래프가 존재하는" 양성 경로(200 + 노드/링크 본문)는 다음 둘이 모두 충족돼야 결정적으로 도달 가능하다.

1. Kafka `diary.created` 이벤트를 발행해 소비시키고,
2. 그 소비 핸들러가 호출하는 **diary 다운스트림**(`DiaryContentClient` Feign,
   `GET http://diary:8082/internal/diaries/{id}/content`)이 떠 있어야 한다.

REST 탐색만으로는 이 소비된-이벤트 상태를 결정적으로 시드할 수 없다(notification 에서 학습한
read-path 한계와 동일). 따라서 두 GET endpoint 는 **결정적 빈/404 케이스로만** 커버된다 —
이는 실제 커버리지 한계이며 가짜로 채우지 않았다. 200 경로 검증은 Kafka 시드 + diary 스텁이
가능한 별도 시나리오(또는 Method 2)의 몫이다.

## outbound HTTP 처리

- 탐색된 두 GET endpoint 는 **outbound HTTP 를 전혀 만들지 않는다**(자기 postgres + Redis 만 읽음).
  도구 1 결과도 `httpCalls: 0`.
- 유일한 outbound 호출(`DiaryContentClient`)은 **Kafka 소비 경로에서만** 호출되며, 탐색되는 REST
  경로에서는 실행되지 않는다. 따라서 `--external-stubs`(WireMock)가 **불필요**했고 사용하지 않았다.
