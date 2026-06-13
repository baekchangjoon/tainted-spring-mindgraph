package com.tainted.mindgraph.web.dto;

import com.tainted.mindgraph.graph.MindLink;
import com.tainted.mindgraph.graph.MindNode;

import java.util.List;

/** 내부 그래프 조회 응답. Java 11 — record 금지, 평범한 클래스. */
public class GraphResponse {

    private List<MindNode> nodes;
    private List<MindLink> links;

    public GraphResponse() {
    }

    public GraphResponse(List<MindNode> nodes, List<MindLink> links) {
        this.nodes = nodes;
        this.links = links;
    }

    public List<MindNode> getNodes() { return nodes; }
    public void setNodes(List<MindNode> nodes) { this.nodes = nodes; }

    public List<MindLink> getLinks() { return links; }
    public void setLinks(List<MindLink> links) { this.links = links; }
}
