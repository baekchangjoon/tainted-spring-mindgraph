package com.tainted.mindgraph.web;

import com.tainted.mindgraph.graph.MindGraph;
import com.tainted.mindgraph.service.GraphService;
import com.tainted.mindgraph.web.dto.GraphResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/graphs")
public class GraphController {

    private final GraphService graphService;

    public GraphController(GraphService graphService) {
        this.graphService = graphService;
    }

    @GetMapping("/user/{userId}")
    public GraphResponse byUser(@PathVariable("userId") String userId) {
        MindGraph graph = graphService.getLatestGraphByUserId(userId);
        return new GraphResponse(graph.getNodes(), graph.getLinks());
    }

    @GetMapping("/diary/{diaryId}")
    public GraphResponse byDiary(@PathVariable("diaryId") String diaryId) {
        MindGraph graph = graphService.getGraphByDiaryId(diaryId);
        return new GraphResponse(graph.getNodes(), graph.getLinks());
    }
}
