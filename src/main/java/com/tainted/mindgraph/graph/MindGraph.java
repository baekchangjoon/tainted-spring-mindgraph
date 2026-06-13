package com.tainted.mindgraph.graph;

import java.util.ArrayList;
import java.util.List;

/** 노드/링크 묶음. 직렬화 시 nodes/links 두 배열로 저장된다. */
public class MindGraph {

    private List<MindNode> nodes = new ArrayList<>();
    private List<MindLink> links = new ArrayList<>();

    public MindGraph() {
    }

    public MindGraph(List<MindNode> nodes, List<MindLink> links) {
        this.nodes = nodes;
        this.links = links;
    }

    public List<MindNode> getNodes() { return nodes; }
    public void setNodes(List<MindNode> nodes) { this.nodes = nodes; }

    public List<MindLink> getLinks() { return links; }
    public void setLinks(List<MindLink> links) { this.links = links; }
}
