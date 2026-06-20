package com.tainted.mindgraph;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.tainted.mindgraph.client.DiaryContent;
import com.tainted.mindgraph.event.DiaryCreatedEvent;
import com.tainted.mindgraph.event.GraphUpdatedEvent;
import com.tainted.mindgraph.graph.MindGraph;
import com.tainted.mindgraph.graph.MindLink;
import com.tainted.mindgraph.graph.MindNode;
import com.tainted.mindgraph.web.dto.GraphResponse;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 직렬화 대상 POJO 들의 getter/setter/생성자 계약과 Jackson 왕복을 검증한다.
 * (no-arg 생성자 + setter 는 역직렬화에 실제로 쓰이므로 행위로서 의미가 있다.)
 */
class PojoContractTest {

    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Test
    void diaryContentSettersAndConstructor() {
        DiaryContent c = new DiaryContent("제목", "본문");
        assertEquals("제목", c.getTitle());
        assertEquals("본문", c.getContent());

        DiaryContent d = new DiaryContent();
        d.setTitle("t");
        d.setContent("c");
        assertEquals("t", d.getTitle());
        assertEquals("c", d.getContent());
    }

    @Test
    void diaryCreatedEventRoundTrips() throws Exception {
        DiaryCreatedEvent e = new DiaryCreatedEvent();
        e.setEventId("e1");
        e.setUserId("u1");
        e.setDiaryId("d1");
        e.setPrimaryEmotion("joy");
        e.setEnergyScore(5);
        e.setOccurredAt(Instant.parse("2026-06-20T00:00:00Z"));

        DiaryCreatedEvent back = mapper.readValue(mapper.writeValueAsString(e), DiaryCreatedEvent.class);
        assertEquals("e1", back.getEventId());
        assertEquals("u1", back.getUserId());
        assertEquals("d1", back.getDiaryId());
        assertEquals("joy", back.getPrimaryEmotion());
        assertEquals(5, back.getEnergyScore());
        assertEquals(Instant.parse("2026-06-20T00:00:00Z"), back.getOccurredAt());
    }

    @Test
    void graphUpdatedEventSettersAndConstructor() {
        GraphUpdatedEvent e = new GraphUpdatedEvent("e", "u", "d", 4, Instant.parse("2026-06-20T00:00:00Z"));
        assertEquals("e", e.getEventId());
        assertEquals("u", e.getUserId());
        assertEquals("d", e.getDiaryId());
        assertEquals(4, e.getNodeCount());
        assertEquals(Instant.parse("2026-06-20T00:00:00Z"), e.getOccurredAt());

        GraphUpdatedEvent s = new GraphUpdatedEvent();
        s.setEventId("e2");
        s.setUserId("u2");
        s.setDiaryId("d2");
        s.setNodeCount(9);
        s.setOccurredAt(Instant.parse("2026-06-21T00:00:00Z"));
        assertEquals("e2", s.getEventId());
        assertEquals("u2", s.getUserId());
        assertEquals("d2", s.getDiaryId());
        assertEquals(9, s.getNodeCount());
        assertEquals(Instant.parse("2026-06-21T00:00:00Z"), s.getOccurredAt());
    }

    @Test
    void graphResponseSettersAndConstructor() {
        GraphResponse r = new GraphResponse(
                List.of(new MindNode("a", "EMOTION", 1.0, "POSITIVE")),
                List.of(new MindLink("a", "b", "TRIGGERS")));
        assertEquals(1, r.getNodes().size());
        assertEquals(1, r.getLinks().size());

        GraphResponse s = new GraphResponse();
        s.setNodes(List.of(new MindNode()));
        s.setLinks(List.of(new MindLink()));
        assertEquals(1, s.getNodes().size());
        assertEquals(1, s.getLinks().size());
    }

    @Test
    void mindNodeSettersCoverAllFields() {
        MindNode n = new MindNode();
        n.setId("상사");
        n.setGroup("STRESSOR");
        n.setIntensity(3.0);
        n.setSentiment("NEGATIVE");
        assertEquals("상사", n.getId());
        assertEquals("STRESSOR", n.getGroup());
        assertEquals(3.0, n.getIntensity(), 0.0001);
        assertEquals("NEGATIVE", n.getSentiment());
    }

    @Test
    void mindLinkSettersCoverAllFields() {
        MindLink l = new MindLink();
        l.setSource("a");
        l.setTarget("b");
        l.setRelationType("MITIGATES");
        assertEquals("a", l.getSource());
        assertEquals("b", l.getTarget());
        assertEquals("MITIGATES", l.getRelationType());
    }

    @Test
    void mindGraphDefaultConstructorAndSetters() {
        MindGraph g = new MindGraph();
        assertNotNull(g.getNodes());
        assertNotNull(g.getLinks());
        assertTrue(g.getNodes().isEmpty());

        g.setNodes(List.of(new MindNode("x", "EMOTION", 1.0, "POSITIVE")));
        g.setLinks(List.of(new MindLink("x", "y", "TRIGGERS")));
        assertEquals(1, g.getNodes().size());
        assertEquals(1, g.getLinks().size());
    }

    @Test
    void mindGraphSerializesToNodesAndLinksArrays() throws Exception {
        MindGraph g = new MindGraph(
                List.of(new MindNode("상사", "STRESSOR", 2.0, "NEGATIVE")),
                List.of(new MindLink("상사", "불안", "TRIGGERS")));
        String json = mapper.writeValueAsString(g);
        assertTrue(json.contains("\"nodes\""));
        assertTrue(json.contains("\"links\""));

        MindGraph back = mapper.readValue(json, MindGraph.class);
        assertEquals("상사", back.getNodes().get(0).getId());
        assertEquals("TRIGGERS", back.getLinks().get(0).getRelationType());
    }
}
