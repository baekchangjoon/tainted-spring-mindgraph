package com.tainted.mindgraph.graph;

/**
 * 마음 그래프 간선.
 * relationType ∈ {TRIGGERS, MITIGATES, ASSOCIATED_WITH}
 */
public class MindLink {

    private String source;
    private String target;
    private String relationType;

    public MindLink() {
    }

    public MindLink(String source, String target, String relationType) {
        this.source = source;
        this.target = target;
        this.relationType = relationType;
    }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public String getTarget() { return target; }
    public void setTarget(String target) { this.target = target; }

    public String getRelationType() { return relationType; }
    public void setRelationType(String relationType) { this.relationType = relationType; }
}
