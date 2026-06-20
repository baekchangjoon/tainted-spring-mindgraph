package com.tainted.mindgraph.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** graph.updated 발행기: 직렬화 + Kafka 전송 위임, 실패 경로 검증. */
@ExtendWith(MockitoExtension.class)
class GraphEventPublisherTest {

    @Mock
    @SuppressWarnings("unchecked")
    private KafkaTemplate<String, String> kafkaTemplate;

    @Test
    void publishesSerializedEventKeyedByUserId() {
        GraphEventPublisher publisher = new GraphEventPublisher(
                kafkaTemplate, new ObjectMapper().registerModule(new JavaTimeModule()), "graph.updated");
        GraphUpdatedEvent event = new GraphUpdatedEvent(
                "evt-1", "user-9", "diary-9", 3, Instant.parse("2026-06-20T00:00:00Z"));

        publisher.publishGraphUpdated(event);

        org.mockito.ArgumentCaptor<String> payload = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(eq("graph.updated"), eq("user-9"), payload.capture());
        assertTrue(payload.getValue().contains("\"userId\":\"user-9\""));
        assertTrue(payload.getValue().contains("\"nodeCount\":3"));
    }

    @Test
    void wrapsSerializationFailureInIllegalState() throws Exception {
        ObjectMapper boom = mock(ObjectMapper.class);
        when(boom.writeValueAsString(org.mockito.ArgumentMatchers.any()))
                .thenThrow(new JsonProcessingException("boom") {});
        GraphEventPublisher publisher = new GraphEventPublisher(kafkaTemplate, boom, "graph.updated");

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> publisher.publishGraphUpdated(new GraphUpdatedEvent()));
        assertTrue(ex.getMessage().contains("graph.updated"));
    }
}
