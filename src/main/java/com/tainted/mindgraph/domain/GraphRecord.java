package com.tainted.mindgraph.domain;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "graph_record")
public class GraphRecord {

    @Id
    @Column(name = "diary_id", length = 64)
    private String diaryId;

    @Column(name = "user_id", nullable = false, length = 64)
    private String userId;

    @Column(name = "nodes_json", nullable = false, columnDefinition = "text")
    private String nodesJson;

    @Column(name = "links_json", nullable = false, columnDefinition = "text")
    private String linksJson;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected GraphRecord() {
    }

    public GraphRecord(String diaryId, String userId, String nodesJson, String linksJson, Instant updatedAt) {
        this.diaryId = diaryId;
        this.userId = userId;
        this.nodesJson = nodesJson;
        this.linksJson = linksJson;
        this.updatedAt = updatedAt;
    }

    public String getDiaryId() { return diaryId; }
    public String getUserId() { return userId; }
    public String getNodesJson() { return nodesJson; }
    public String getLinksJson() { return linksJson; }
    public Instant getUpdatedAt() { return updatedAt; }
}
