package com.tainted.mindgraph.web;

import com.tainted.mindgraph.error.GraphNotFoundException;
import com.tainted.mindgraph.graph.MindGraph;
import com.tainted.mindgraph.graph.MindLink;
import com.tainted.mindgraph.graph.MindNode;
import com.tainted.mindgraph.service.GraphService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.equalTo;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GraphController + GlobalExceptionHandler 를 @WebMvcTest 로 검증한다.
 * 404 는 실제 동작(application/problem+json) 을 단언한다.
 */
@WebMvcTest(GraphController.class)
class GraphControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockBean private GraphService graphService;

    @Test
    void byUserReturnsGraphResponse() throws Exception {
        MindGraph graph = new MindGraph(
                List.of(new MindNode("행복", "EMOTION", 1.0, "POSITIVE")),
                List.of());
        when(graphService.getLatestGraphByUserId("user-1")).thenReturn(graph);

        mockMvc.perform(get("/internal/graphs/user/user-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nodes.size()", equalTo(1)))
                .andExpect(jsonPath("$.nodes[0].id", equalTo("행복")))
                .andExpect(jsonPath("$.nodes[0].group", equalTo("EMOTION")))
                .andExpect(jsonPath("$.links.size()", equalTo(0)));
    }

    @Test
    void byDiaryReturnsNodesAndLinks() throws Exception {
        MindGraph graph = new MindGraph(
                List.of(new MindNode("상사", "STRESSOR", 2.0, "NEGATIVE"),
                        new MindNode("불안", "EMOTION", 1.0, "NEGATIVE")),
                List.of(new MindLink("상사", "불안", "TRIGGERS")));
        when(graphService.getGraphByDiaryId("diary-1")).thenReturn(graph);

        mockMvc.perform(get("/internal/graphs/diary/diary-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nodes.size()", equalTo(2)))
                .andExpect(jsonPath("$.links[0].source", equalTo("상사")))
                .andExpect(jsonPath("$.links[0].relationType", equalTo("TRIGGERS")));
    }

    @Test
    void notFoundIsRenderedAsProblemJson() throws Exception {
        when(graphService.getGraphByDiaryId("missing"))
                .thenThrow(new GraphNotFoundException("graph not found for diary: missing"));

        mockMvc.perform(get("/internal/graphs/diary/missing"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType("application/problem+json"))
                .andExpect(jsonPath("$.title", equalTo("Graph not found")))
                .andExpect(jsonPath("$.status", equalTo(404)))
                .andExpect(jsonPath("$.type", equalTo("about:blank")))
                .andExpect(jsonPath("$.detail", equalTo("graph not found for diary: missing")));
    }

    @Test
    void notFoundForUserCacheMissIsProblemJson() throws Exception {
        when(graphService.getLatestGraphByUserId("ghost"))
                .thenThrow(new GraphNotFoundException("no cached graph for user: ghost"));

        mockMvc.perform(get("/internal/graphs/user/ghost"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType("application/problem+json"))
                .andExpect(jsonPath("$.detail", equalTo("no cached graph for user: ghost")));
    }
}
