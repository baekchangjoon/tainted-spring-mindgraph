package com.tainted.mindgraph.event;

import java.time.Instant;

/** graph.updated 발행 페이로드. 자기완결적, 추적 헤더 없음. */
public class GraphUpdatedEvent {

    private String eventId;
    private String userId;
    private String diaryId;
    private int nodeCount;
    private Instant occurredAt;

    public GraphUpdatedEvent() {
    }

    public GraphUpdatedEvent(String eventId, String userId, String diaryId, int nodeCount, Instant occurredAt) {
        this.eventId = eventId;
        this.userId = userId;
        this.diaryId = diaryId;
        this.nodeCount = nodeCount;
        this.occurredAt = occurredAt;
    }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getDiaryId() { return diaryId; }
    public void setDiaryId(String diaryId) { this.diaryId = diaryId; }

    public int getNodeCount() { return nodeCount; }
    public void setNodeCount(int nodeCount) { this.nodeCount = nodeCount; }

    public Instant getOccurredAt() { return occurredAt; }
    public void setOccurredAt(Instant occurredAt) { this.occurredAt = occurredAt; }
}
