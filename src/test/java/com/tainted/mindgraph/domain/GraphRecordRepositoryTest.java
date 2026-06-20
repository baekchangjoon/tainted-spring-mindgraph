package com.tainted.mindgraph.domain;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * GraphRecordRepository 영속/조회를 실제 Postgres(Testcontainers) 에서 검증한다.
 * @AutoConfigureTestDatabase(replace=NONE) 로 임베디드 DB 치환을 막고 컨테이너 DataSource 를 쓴다.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class GraphRecordRepositoryTest {

    @Container
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16-alpine").withDatabaseName("mindgraph");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", postgres::getJdbcUrl);
        r.add("spring.datasource.username", postgres::getUsername);
        r.add("spring.datasource.password", postgres::getPassword);
        r.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }

    @Autowired
    private GraphRecordRepository repository;

    @Test
    void savesAndFindsByDiaryId() {
        Instant now = Instant.parse("2026-06-20T00:00:00Z");
        repository.save(new GraphRecord("diary-1", "user-1",
                "[{\"id\":\"상사\"}]", "[{\"source\":\"상사\"}]", now));

        Optional<GraphRecord> found = repository.findById("diary-1");

        assertTrue(found.isPresent());
        GraphRecord rec = found.get();
        assertEquals("user-1", rec.getUserId());
        assertEquals("[{\"id\":\"상사\"}]", rec.getNodesJson());
        assertEquals("[{\"source\":\"상사\"}]", rec.getLinksJson());
        assertEquals(now, rec.getUpdatedAt());
    }

    @Test
    void findByIdReturnsEmptyWhenAbsent() {
        assertFalse(repository.findById("does-not-exist").isPresent());
    }

    @Test
    void saveOverwritesExistingRecordForSamePrimaryKey() {
        Instant t1 = Instant.parse("2026-06-20T00:00:00Z");
        Instant t2 = Instant.parse("2026-06-21T00:00:00Z");
        repository.save(new GraphRecord("diary-2", "user-1", "[]", "[]", t1));
        repository.save(new GraphRecord("diary-2", "user-1", "[{\"id\":\"행복\"}]", "[]", t2));

        GraphRecord rec = repository.findById("diary-2").orElseThrow();
        assertEquals("[{\"id\":\"행복\"}]", rec.getNodesJson());
        assertEquals(t2, rec.getUpdatedAt());
        assertEquals(1, repository.count());
    }
}
