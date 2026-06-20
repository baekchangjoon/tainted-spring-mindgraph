package com.tainted.mindgraph.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tainted.mindgraph.cache.GraphCache;
import com.tainted.mindgraph.client.DiaryContent;
import com.tainted.mindgraph.client.DiaryContentClient;
import com.tainted.mindgraph.domain.GraphRecord;
import com.tainted.mindgraph.domain.GraphRecordRepository;
import com.tainted.mindgraph.error.GraphNotFoundException;
import com.tainted.mindgraph.event.DiaryCreatedEvent;
import com.tainted.mindgraph.event.GraphEventPublisher;
import com.tainted.mindgraph.event.GraphUpdatedEvent;
import com.tainted.mindgraph.graph.MindGraph;
import com.tainted.mindgraph.graph.RuleBasedGraphExtractor;
import com.tainted.mindgraph.id.IdGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * GraphService 의 핵심 흐름을 순수 단위(Mockito)로 검증한다.
 * 실제 추출기(RuleBasedGraphExtractor)와 실제 ObjectMapper 를 사용해 직렬화/복원 왕복도 진짜로 검증.
 */
@ExtendWith(MockitoExtension.class)
class GraphServiceTest {

    @Mock private DiaryContentClient diaryContentClient;
    @Mock private GraphRecordRepository repository;
    @Mock private GraphCache cache;
    @Mock private GraphEventPublisher publisher;
    @Mock private IdGenerator idGenerator;

    private final RuleBasedGraphExtractor extractor = new RuleBasedGraphExtractor();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Clock fixedClock = Clock.fixed(Instant.parse("2026-06-20T00:00:00Z"), ZoneOffset.UTC);

    private GraphService service;

    @BeforeEach
    void setUp() {
        service = new GraphService(diaryContentClient, extractor, repository, cache,
                publisher, objectMapper, idGenerator, fixedClock);
    }

    @Test
    void handleDiaryCreatedExtractsPersistsCachesAndPublishes() {
        DiaryCreatedEvent event = event("evt-1", "user-7", "diary-9");
        when(diaryContentClient.getContent("diary-9"))
                .thenReturn(new DiaryContent("제목", "상사 때문에 불안했지만 운동하니 평온."));
        when(idGenerator.newId()).thenReturn("graph-evt-id");

        service.handleDiaryCreated(event);

        // 저장된 레코드 검증
        ArgumentCaptor<GraphRecord> recCaptor = ArgumentCaptor.forClass(GraphRecord.class);
        verify(repository).save(recCaptor.capture());
        GraphRecord saved = recCaptor.getValue();
        assertEquals("diary-9", saved.getDiaryId());
        assertEquals("user-7", saved.getUserId());
        assertEquals(Instant.parse("2026-06-20T00:00:00Z"), saved.getUpdatedAt());
        assertTrue(saved.getNodesJson().contains("상사"));
        assertTrue(saved.getLinksJson().contains("TRIGGERS"));

        // 캐시 저장 검증 (userId 키, 전체 그래프 JSON)
        ArgumentCaptor<String> cacheJson = ArgumentCaptor.forClass(String.class);
        verify(cache).putLatest(org.mockito.ArgumentMatchers.eq("user-7"), cacheJson.capture());
        assertTrue(cacheJson.getValue().contains("nodes"));
        assertTrue(cacheJson.getValue().contains("links"));

        // 이벤트 발행 검증 (nodeCount = 상사,불안,운동,평온 = 4)
        ArgumentCaptor<GraphUpdatedEvent> evtCaptor = ArgumentCaptor.forClass(GraphUpdatedEvent.class);
        verify(publisher).publishGraphUpdated(evtCaptor.capture());
        GraphUpdatedEvent published = evtCaptor.getValue();
        assertEquals("graph-evt-id", published.getEventId());
        assertEquals("user-7", published.getUserId());
        assertEquals("diary-9", published.getDiaryId());
        assertEquals(4, published.getNodeCount());
        assertEquals(Instant.parse("2026-06-20T00:00:00Z"), published.getOccurredAt());
    }

    @Test
    void handleDiaryCreatedTreatsNullContentAsEmptyGraph() {
        DiaryCreatedEvent event = event("evt-2", "user-1", "diary-empty");
        when(diaryContentClient.getContent("diary-empty"))
                .thenReturn(new DiaryContent("제목", null)); // content == null
        when(idGenerator.newId()).thenReturn("id-x");

        service.handleDiaryCreated(event);

        ArgumentCaptor<GraphUpdatedEvent> evtCaptor = ArgumentCaptor.forClass(GraphUpdatedEvent.class);
        verify(publisher).publishGraphUpdated(evtCaptor.capture());
        assertEquals(0, evtCaptor.getValue().getNodeCount(), "null 본문은 빈 그래프");
        verify(repository).save(any(GraphRecord.class));
    }

    @Test
    void getGraphByDiaryIdRestoresStoredGraph() {
        GraphRecord record = new GraphRecord("diary-5", "user-2",
                "[{\"id\":\"상사\",\"group\":\"STRESSOR\",\"intensity\":2.0,\"sentiment\":\"NEGATIVE\"}]",
                "[{\"source\":\"상사\",\"target\":\"불안\",\"relationType\":\"TRIGGERS\"}]",
                Instant.now());
        when(repository.findById("diary-5")).thenReturn(Optional.of(record));

        MindGraph graph = service.getGraphByDiaryId("diary-5");

        assertEquals(1, graph.getNodes().size());
        assertEquals("상사", graph.getNodes().get(0).getId());
        assertEquals(2.0, graph.getNodes().get(0).getIntensity(), 0.0001);
        assertEquals(1, graph.getLinks().size());
        assertEquals("TRIGGERS", graph.getLinks().get(0).getRelationType());
    }

    @Test
    void getGraphByDiaryIdThrowsWhenMissing() {
        when(repository.findById("nope")).thenReturn(Optional.empty());
        GraphNotFoundException ex = assertThrows(GraphNotFoundException.class,
                () -> service.getGraphByDiaryId("nope"));
        assertTrue(ex.getMessage().contains("nope"));
        verify(publisher, never()).publishGraphUpdated(any());
    }

    @Test
    void getGraphByDiaryIdThrowsIllegalStateOnCorruptStoredJson() {
        GraphRecord record = new GraphRecord("diary-bad", "user-2",
                "NOT-VALID-JSON", "[]", Instant.now());
        when(repository.findById("diary-bad")).thenReturn(Optional.of(record));
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.getGraphByDiaryId("diary-bad"));
        assertTrue(ex.getMessage().contains("diary-bad"));
    }

    @Test
    void getLatestGraphByUserIdReturnsCachedGraph() {
        when(cache.getLatest("user-3")).thenReturn(Optional.of(
                "{\"nodes\":[{\"id\":\"행복\",\"group\":\"EMOTION\",\"intensity\":1.0,\"sentiment\":\"POSITIVE\"}],\"links\":[]}"));

        MindGraph graph = service.getLatestGraphByUserId("user-3");

        assertEquals(1, graph.getNodes().size());
        assertEquals("행복", graph.getNodes().get(0).getId());
        assertTrue(graph.getLinks().isEmpty());
    }

    @Test
    void getLatestGraphByUserIdThrowsWhenNoCache() {
        when(cache.getLatest("ghost")).thenReturn(Optional.empty());
        GraphNotFoundException ex = assertThrows(GraphNotFoundException.class,
                () -> service.getLatestGraphByUserId("ghost"));
        assertTrue(ex.getMessage().contains("ghost"));
    }

    @Test
    void getLatestGraphByUserIdThrowsIllegalStateOnCorruptCache() {
        when(cache.getLatest("user-4")).thenReturn(Optional.of("}{bad-json"));
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.getLatestGraphByUserId("user-4"));
        assertTrue(ex.getMessage().contains("user-4"));
    }

    private DiaryCreatedEvent event(String eventId, String userId, String diaryId) {
        DiaryCreatedEvent e = new DiaryCreatedEvent();
        e.setEventId(eventId);
        e.setUserId(userId);
        e.setDiaryId(diaryId);
        e.setPrimaryEmotion("anxiety");
        e.setEnergyScore(3);
        e.setOccurredAt(Instant.parse("2026-06-19T00:00:00Z"));
        return e;
    }
}
