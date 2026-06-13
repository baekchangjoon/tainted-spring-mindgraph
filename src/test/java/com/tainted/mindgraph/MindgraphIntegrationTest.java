package com.tainted.mindgraph;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.tainted.mindgraph.client.DiaryContent;
import com.tainted.mindgraph.client.DiaryContentClient;
import io.restassured.RestAssured;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.Collections;
import java.util.Properties;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.fail;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class MindgraphIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16-alpine").withDatabaseName("mindgraph");

    @Container
    static GenericContainer<?> redis =
            new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @Container
    static KafkaContainer kafka =
            new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.6.1"));

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", postgres::getJdbcUrl);
        r.add("spring.datasource.username", postgres::getUsername);
        r.add("spring.datasource.password", postgres::getPassword);
        r.add("spring.redis.host", redis::getHost);
        r.add("spring.redis.port", () -> redis.getMappedPort(6379));
        r.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    }

    /** diary-service 를 띄우지 않도록 Feign 클라이언트를 고정 본문 스텁으로 대체. */
    @TestConfiguration
    static class StubDiaryClientConfig {
        @Bean
        @Primary
        DiaryContentClient stubDiaryContentClient() {
            return id -> new DiaryContent("제목",
                    "오늘 직장 상사 때문에 불안했지만 저녁에 운동을 하고 나니 평온해졌다.");
        }
    }

    @LocalServerPort
    int port;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
    }

    @Test
    void diaryCreatedProducesPersistedGraphAndGraphUpdatedEvent() throws Exception {
        String userId = "user-1";
        String diaryId = "diary-" + UUID.randomUUID();

        // graph.updated 를 미리 구독.
        KafkaConsumer<String, String> consumer = newConsumer();
        consumer.subscribe(Collections.singletonList("graph.updated"));

        // diary.created 발행.
        String event = "{"
                + "\"eventId\":\"" + UUID.randomUUID() + "\","
                + "\"userId\":\"" + userId + "\","
                + "\"diaryId\":\"" + diaryId + "\","
                + "\"primaryEmotion\":\"anxiety\","
                + "\"energyScore\":3,"
                + "\"occurredAt\":\"2026-06-13T00:00:00Z\"}";
        try (KafkaProducer<String, String> producer = newProducer()) {
            producer.send(new ProducerRecord<>("diary.created", userId, event)).get();
        }

        // 소비/저장 완료까지 폴링(최대 ~30초).
        awaitGraphPersisted(diaryId);

        // 그래프 검증: 상사(STRESSOR), 운동(COPING), 불안(EMOTION), 평온(EMOTION) → 4노드.
        given().when().get("/internal/graphs/diary/" + diaryId)
                .then().statusCode(200)
                .body("nodes.size()", org.hamcrest.Matchers.equalTo(4))
                .body("nodes[0].id", org.hamcrest.Matchers.equalTo("상사"))
                .body("nodes[0].group", org.hamcrest.Matchers.equalTo("STRESSOR"))
                .body("links.size()", org.hamcrest.Matchers.equalTo(4));

        // 사용자 최신 캐시도 동일 노드 수.
        given().when().get("/internal/graphs/user/" + userId)
                .then().statusCode(200)
                .body("nodes.size()", org.hamcrest.Matchers.equalTo(4));

        // graph.updated 메시지 수신 검증.
        JsonNode produced = pollFor(consumer, diaryId);
        assertNotNull(produced, "graph.updated 메시지를 수신해야 한다");
        assertEquals(userId, produced.get("userId").asText());
        assertEquals(4, produced.get("nodeCount").asInt());
        consumer.close();
    }

    @Test
    void unknownDiaryGraphReturnsProblemJson() {
        given().when().get("/internal/graphs/diary/does-not-exist")
                .then().statusCode(404)
                .contentType("application/problem+json")
                .body("title", org.hamcrest.Matchers.equalTo("Graph not found"));
    }

    private void awaitGraphPersisted(String diaryId) throws InterruptedException {
        for (int i = 0; i < 60; i++) {
            int status = given().when().get("/internal/graphs/diary/" + diaryId)
                    .then().extract().statusCode();
            if (status == 200) {
                return;
            }
            Thread.sleep(500);
        }
        fail("graph was not persisted within timeout for diary: " + diaryId);
    }

    private JsonNode pollFor(KafkaConsumer<String, String> consumer, String diaryId) throws Exception {
        long deadline = System.currentTimeMillis() + 20_000;
        while (System.currentTimeMillis() < deadline) {
            ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(500));
            for (ConsumerRecord<String, String> rec : records) {
                JsonNode node = objectMapper.readTree(rec.value());
                if (node.has("diaryId") && diaryId.equals(node.get("diaryId").asText())) {
                    return node;
                }
            }
        }
        return null;
    }

    private KafkaConsumer<String, String> newConsumer() {
        Properties p = new Properties();
        p.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers());
        p.put(ConsumerConfig.GROUP_ID_CONFIG, "it-verifier-" + UUID.randomUUID());
        p.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        p.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        p.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        return new KafkaConsumer<>(p);
    }

    private KafkaProducer<String, String> newProducer() {
        Properties p = new Properties();
        p.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers());
        p.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        p.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        return new KafkaProducer<>(p);
    }
}
