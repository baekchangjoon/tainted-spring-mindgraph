package com.tainted.mindgraph.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;

/** diary.created 소비 페이로드. 스키마 드리프트 허용 — 모르는 필드는 무시. */
@JsonIgnoreProperties(ignoreUnknown = true)
public class DiaryCreatedEvent {

    private String eventId;
    private String userId;
    private String diaryId;
    private String primaryEmotion;
    private Integer energyScore;
    private Instant occurredAt;

    public DiaryCreatedEvent() {
    }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getDiaryId() { return diaryId; }
    public void setDiaryId(String diaryId) { this.diaryId = diaryId; }

    public String getPrimaryEmotion() { return primaryEmotion; }
    public void setPrimaryEmotion(String primaryEmotion) { this.primaryEmotion = primaryEmotion; }

    public Integer getEnergyScore() { return energyScore; }
    public void setEnergyScore(Integer energyScore) { this.energyScore = energyScore; }

    public Instant getOccurredAt() { return occurredAt; }
    public void setOccurredAt(Instant occurredAt) { this.occurredAt = occurredAt; }
}
