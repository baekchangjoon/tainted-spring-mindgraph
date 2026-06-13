package com.tainted.mindgraph.service;

import com.fasterxml.jackson.core.JsonProcessingException;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class GraphService {

    private final DiaryContentClient diaryContentClient;
    private final RuleBasedGraphExtractor extractor;
    private final GraphRecordRepository repository;
    private final GraphCache cache;
    private final GraphEventPublisher publisher;
    private final ObjectMapper objectMapper;
    private final IdGenerator idGenerator;
    private final Clock clock;

    public GraphService(DiaryContentClient diaryContentClient,
                        RuleBasedGraphExtractor extractor,
                        GraphRecordRepository repository,
                        GraphCache cache,
                        GraphEventPublisher publisher,
                        ObjectMapper objectMapper,
                        IdGenerator idGenerator,
                        Clock clock) {
        this.diaryContentClient = diaryContentClient;
        this.extractor = extractor;
        this.repository = repository;
        this.cache = cache;
        this.publisher = publisher;
        this.objectMapper = objectMapper;
        this.idGenerator = idGenerator;
        this.clock = clock;
    }

    /** diary.created 처리: 본문 조회 → 추출 → 저장 → 캐시 → graph.updated 발행. */
    @Transactional
    public void handleDiaryCreated(DiaryCreatedEvent event) {
        DiaryContent content = diaryContentClient.getContent(event.getDiaryId());
        String text = content.getContent() == null ? "" : content.getContent();

        MindGraph graph = extractor.extract(text);
        Instant now = Instant.now(clock);

        String nodesJson = writeJson(graph.getNodes());
        String linksJson = writeJson(graph.getLinks());

        repository.save(new GraphRecord(
                event.getDiaryId(), event.getUserId(), nodesJson, linksJson, now));

        cache.putLatest(event.getUserId(), writeJson(graph));

        publisher.publishGraphUpdated(new GraphUpdatedEvent(
                idGenerator.newId(),
                event.getUserId(),
                event.getDiaryId(),
                graph.getNodes().size(),
                now));
    }

    /** diaryId 의 저장된 그래프를 MindGraph 로 복원. */
    @Transactional(readOnly = true)
    public MindGraph getGraphByDiaryId(String diaryId) {
        GraphRecord record = repository.findById(diaryId)
                .orElseThrow(() -> new GraphNotFoundException("graph not found for diary: " + diaryId));
        return toMindGraph(record);
    }

    /** userId 의 최신 캐시 그래프를 MindGraph 로 복원. */
    @Transactional(readOnly = true)
    public MindGraph getLatestGraphByUserId(String userId) {
        String json = cache.getLatest(userId)
                .orElseThrow(() -> new GraphNotFoundException("no cached graph for user: " + userId));
        try {
            return objectMapper.readValue(json, MindGraph.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("corrupt cached graph for user: " + userId, e);
        }
    }

    private MindGraph toMindGraph(GraphRecord record) {
        try {
            MindGraph graph = new MindGraph();
            graph.setNodes(objectMapper.readValue(record.getNodesJson(),
                    objectMapper.getTypeFactory().constructCollectionType(
                            java.util.List.class, com.tainted.mindgraph.graph.MindNode.class)));
            graph.setLinks(objectMapper.readValue(record.getLinksJson(),
                    objectMapper.getTypeFactory().constructCollectionType(
                            java.util.List.class, com.tainted.mindgraph.graph.MindLink.class)));
            return graph;
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("corrupt stored graph for diary: " + record.getDiaryId(), e);
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("failed to serialize graph", e);
        }
    }
}
