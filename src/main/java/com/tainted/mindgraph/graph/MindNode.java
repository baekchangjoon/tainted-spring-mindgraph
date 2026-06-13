package com.tainted.mindgraph.graph;

/**
 * 마음 그래프 노드.
 * group ∈ {STRESSOR, SUPPORTER, COPING_MECHANISM, EMOTION}
 * sentiment ∈ {POSITIVE, NEGATIVE, NEUTRAL}
 */
public class MindNode {

    private String id;        // 라벨 (예: "직장 상사")
    private String group;
    private double intensity;
    private String sentiment;

    public MindNode() {
    }

    public MindNode(String id, String group, double intensity, String sentiment) {
        this.id = id;
        this.group = group;
        this.intensity = intensity;
        this.sentiment = sentiment;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getGroup() { return group; }
    public void setGroup(String group) { this.group = group; }

    public double getIntensity() { return intensity; }
    public void setIntensity(double intensity) { this.intensity = intensity; }

    public String getSentiment() { return sentiment; }
    public void setSentiment(String sentiment) { this.sentiment = sentiment; }
}
