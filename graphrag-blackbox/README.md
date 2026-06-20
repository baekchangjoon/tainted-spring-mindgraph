# graphrag-blackbox (mindgraph · Method 1)

graph-rag 테스트 생성기(**Method 1** = 도구 1 `graph-rag-builder` 로 코드 사실을 그래프로
캡처 → 도구 2 `test-generator` 로 RestAssured 테스트를 결정적 합성)로 mindgraph 서비스에 대해
생성한 **out-of-process 블랙박스 REST 테스트** 자산이다. LLM 없음, 같은 입력이면 같은 결과.

자기 완결형(self-contained) 아카이브다 — 생성 소스, 그래프 사실(`graph.json`),
탐색 리포트, 도구 2 요청 스펙, `junit-platform.properties`, 격리 소스 + 사유를 모두 담는다.

## 결과 요약

- **탐색 endpoint:** 2 — `GET /internal/graphs/diary/{diaryId}`, `GET /internal/graphs/user/{userId}`
  (둘 다 인증 없음, postgres + Redis 읽기 전용 핸들러)
- **생성 테스트:** 5 (diary 3 + user 2)
- **GREEN: 4 / 격리: 1 / 미해결 fail: 0**
- **outbound HTTP:** 탐색 경로에서 **없음**(`httpCalls: 0`). 유일한 Feign 호출
  `DiaryContentClient`(→ diary 서비스)는 **Kafka 소비 경로 전용**이라 REST 탐색에서 실행되지 않음
  → WireMock `--external-stubs` **불필요**.
- 격리 1건 = `GraphByDiaryTest.s500_1`, 사유는 `KNOWN-LIMITATIONS.md`(재생되지 않는 stale-seed).

## 디렉터리

```
graphrag-blackbox/
  generated-tests/                 # GREEN 4건 (하니스로 그대로 복사해 실행)
    io/graphrag/generated/mindgraph/
      GraphByDiaryTest.java         # s404_1, s404_2 (s500_1 은 격리되어 제외)
      GraphByUserTest.java          # s404_1, s404_2
    junit-platform.properties
    generation-result.json
  quarantine/
    io/graphrag/generated/mindgraph/quarantine/
      GraphByDiaryStaleSeedQuarantineTest.java   # 격리된 s500_1 (단언 원본 그대로)
    GraphByDiaryTest.pristine.java  # 도구 2 가 emit 한 원본(3 시나리오) 기록용
  graph/
    graph.json                      # 도구 1 캡처 사실(endpoint/path/sql/seed/kafka)
    exploration-report.json
  requests/
    request-graph-by-diary.json     # 도구 2 입력
    request-graph-by-user.json
  KNOWN-LIMITATIONS.md
  README.md
```

## 정확한 재현 절차

전제: Docker 데몬, Corretto 17, graph-rag 레포가 빌드돼 있어야 한다.

```bash
# 경로 변수
MG=/Users/changjoonbaek/github_tainted-spring/tainted-spring-mindgraph
GR=/Users/changjoonbaek/github_graph-rag-test-generator/graph-rag
PLAT=/Users/changjoonbaek/github_tainted-spring/tainted-spring-platform
J17=/Users/changjoonbaek/Library/Java/JavaVirtualMachines/corretto-17.0.18/Contents/Home
export JAVA_HOME=$J17
W=$GR/.work/mindgraph

# 0) SUT boot jar 빌드 (Maven, Corretto 17). 산출물: target/mindgraph-service-0.1.0.jar
( cd $MG && JAVA_HOME=$J17 mvn -q -DskipTests package )

# 1) 도구 1 — graph-rag-builder: SUT 를 Testcontainers 외부 프로세스로 띄워 탐색 → graph.json
#    mindgraph 는 postgres 사용(멀티 DB compose 라 --db-service postgres 필수),
#    diary.created 소비 → --with-kafka, Redis 캐시 → --with-redis.
cd $GR
rm -rf "$W" && mkdir -p "$W"
./gradlew :graph-rag-builder:run --args="build \
  --sut-src   $MG/src/main/java \
  --sut-resources $MG/src/main/resources \
  --sut-jar   $MG/target/mindgraph-service-0.1.0.jar \
  --sut-compose $PLAT/docker-compose.yml \
  --sut-id mindgraph --db-service postgres --with-kafka --with-redis \
  --sut-java-home $J17 \
  --out $W/graph-out"

# 2) 도구 2 — test-generator: endpoint 별 요청 스펙으로 테스트 합성 (authMode DISABLED)
mkdir -p "$W/requests" "$W/generated"
cp requests/request-graph-by-*.json "$W/requests/"   # 이 아카이브의 requests/ 사용
./gradlew :test-generator:run --args="generate --request $W/requests/request-graph-by-diary.json --graph $W/graph-out --out $W/generated"
./gradlew :test-generator:run --args="generate --request $W/requests/request-graph-by-user.json  --graph $W/graph-out --out $W/generated"

# 3) compose 로 mindgraph 기동 (postgres+redis+kafka 동반). host port 8083, DB 이름 mindgraph
docker compose -p grmindgraph -f $PLAT/docker-compose.yml up -d --build mindgraph
# health 대기:
until curl -fsS http://localhost:8083/actuator/health | grep -q '"status":"UP"'; do sleep 3; done

# 4) GREEN 테스트만 e2e 하니스로 복사해 실행 (격리 s500_1 은 제외).
#    가장 간단: 이 아카이브의 generated-tests/ 를 그대로 복사(이미 s500_1 빠진 GREEN 셋).
GEN=$GR/e2e/build/generated-tests
rm -rf $GEN/io; mkdir -p $GEN
cp -R generated-tests/io $GEN/                                   # 이 아카이브 기준 상대경로
cp generated-tests/junit-platform.properties $GR/e2e/src/test/resources/
APP_BASE_URI=http://localhost:8083 \
JDBC_URL=jdbc:postgresql://localhost:5432/mindgraph JDBC_USER=postgres JDBC_PASS=postgrespw \
KAFKA_BOOTSTRAP_SERVERS=localhost:9092 \
  ./gradlew :e2e:test --rerun
# 기대: BUILD SUCCESSFUL, tests=4 failures=0 errors=0 skipped=0
```

## 정리(cleanup)

```bash
GR=/Users/changjoonbaek/github_graph-rag-test-generator/graph-rag
PLAT=/Users/changjoonbaek/github_tainted-spring/tainted-spring-platform
# 복사한 생성 테스트 제거
rm -rf $GR/e2e/build/generated-tests/io
rm -f  $GR/e2e/src/test/resources/junit-platform.properties
# compose 스택 종료 + 볼륨 삭제
docker compose -p grmindgraph -f $PLAT/docker-compose.yml down -v
```

## Gotchas (실측)

- **postgres DB 이름:** `mindgraph` (멀티 DB compose; `application-docker.yml` →
  `jdbc:postgresql://postgres:5432/mindgraph`). host 매핑 `5432:5432`, user/pass `postgres/postgrespw`.
- **SUT jar 이름:** `mindgraph-service-0.1.0.jar` (pom `artifactId`+`version`).
- **host port:** mindgraph `8083:8083`.
- **Redis:** db 1(`spring.redis.database: 1`), 사용자별 최신 그래프 JSON 캐시(`mindgraph:latest:<userId>`).
  user GET 의 404 는 캐시 미스 경로다.
- **Java:** Spring Boot 2.7 / Java 11 바이트코드지만 Corretto 17 로 빌드·구동(`--sut-java-home` 필수).
- **outbound HTTP 없음:** 탐색되는 두 GET 은 다운스트림을 부르지 않음 → 스텁 불필요(위 참고).
- **격리 1건:** stale-seed(재생 안 되는 시드) 때문에 s500_1 이 404 로 떨어짐 — `KNOWN-LIMITATIONS.md`.
