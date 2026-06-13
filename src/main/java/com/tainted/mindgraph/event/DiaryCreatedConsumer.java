package com.tainted.mindgraph.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tainted.mindgraph.service.GraphService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class DiaryCreatedConsumer {

    private final GraphService graphService;
    private final ObjectMapper objectMapper;

    public DiaryCreatedConsumer(GraphService graphService, ObjectMapper objectMapper) {
        this.graphService = graphService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "${mindgraph.topics.diary-created}", groupId = "${spring.kafka.consumer.group-id}")
    public void onMessage(String message) throws Exception {
        DiaryCreatedEvent event = objectMapper.readValue(message, DiaryCreatedEvent.class);
        graphService.handleDiaryCreated(event);
    }
}
