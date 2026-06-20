package com.tainted.mindgraph.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.tainted.mindgraph.service.GraphService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** Kafka 리스너를 직접 호출해 역직렬화 + 위임을 검증한다(브로커 불필요). */
@ExtendWith(MockitoExtension.class)
class DiaryCreatedConsumerTest {

    @Mock private GraphService graphService;
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Test
    void deserializesEventAndDelegatesToService() throws Exception {
        DiaryCreatedConsumer consumer = new DiaryCreatedConsumer(graphService, objectMapper);
        String json = "{"
                + "\"eventId\":\"e1\","
                + "\"userId\":\"u1\","
                + "\"diaryId\":\"d1\","
                + "\"primaryEmotion\":\"calm\","
                + "\"energyScore\":7,"
                + "\"occurredAt\":\"2026-06-20T00:00:00Z\"}";

        consumer.onMessage(json);

        ArgumentCaptor<DiaryCreatedEvent> captor = ArgumentCaptor.forClass(DiaryCreatedEvent.class);
        verify(graphService).handleDiaryCreated(captor.capture());
        DiaryCreatedEvent event = captor.getValue();
        assertEquals("e1", event.getEventId());
        assertEquals("u1", event.getUserId());
        assertEquals("d1", event.getDiaryId());
        assertEquals("calm", event.getPrimaryEmotion());
        assertEquals(7, event.getEnergyScore());
    }

    @Test
    void ignoresUnknownFieldsViaSchemaDrift() throws Exception {
        DiaryCreatedConsumer consumer = new DiaryCreatedConsumer(graphService, objectMapper);
        String json = "{\"diaryId\":\"d2\",\"userId\":\"u2\",\"brandNewField\":\"surprise\"}";

        consumer.onMessage(json);

        ArgumentCaptor<DiaryCreatedEvent> captor = ArgumentCaptor.forClass(DiaryCreatedEvent.class);
        verify(graphService).handleDiaryCreated(captor.capture());
        assertEquals("d2", captor.getValue().getDiaryId());
    }

    @Test
    void propagatesExceptionOnMalformedJson() {
        DiaryCreatedConsumer consumer = new DiaryCreatedConsumer(graphService, objectMapper);
        assertThrows(Exception.class, () -> consumer.onMessage("not-json"));
        verify(graphService, never()).handleDiaryCreated(org.mockito.ArgumentMatchers.any());
    }
}
