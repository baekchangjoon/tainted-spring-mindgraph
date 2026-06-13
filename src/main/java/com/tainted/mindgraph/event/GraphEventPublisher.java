package com.tainted.mindgraph.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class GraphEventPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String graphUpdatedTopic;

    public GraphEventPublisher(KafkaTemplate<String, String> kafkaTemplate,
                               ObjectMapper objectMapper,
                               @Value("${mindgraph.topics.graph-updated}") String graphUpdatedTopic) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.graphUpdatedTopic = graphUpdatedTopic;
    }

    public void publishGraphUpdated(GraphUpdatedEvent event) {
        try {
            String json = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(graphUpdatedTopic, event.getUserId(), json);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("failed to serialize graph.updated", e);
        }
    }
}
