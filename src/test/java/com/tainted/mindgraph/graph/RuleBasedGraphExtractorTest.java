package com.tainted.mindgraph.graph;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class RuleBasedGraphExtractorTest {

    private final RuleBasedGraphExtractor extractor = new RuleBasedGraphExtractor();

    @Test
    void extractsDeterministicNodesAndLinksForFixedKoreanText() {
        // 상사(STRESSOR/NEGATIVE), 운동(COPING_MECHANISM/POSITIVE),
        // 불안(EMOTION/NEGATIVE), 평온(EMOTION/POSITIVE) 키워드 포함.
        String content = "오늘 직장 상사 때문에 불안했지만 저녁에 운동을 하고 나니 평온해졌다. 상사 생각은 여전했다.";

        MindGraph graph = extractor.extract(content);

        // 노드: 상사, 운동, 불안, 평온 → 4개
        List<String> nodeIds = graph.getNodes().stream()
                .map(MindNode::getId).collect(Collectors.toList());
        assertEquals(List.of("상사", "운동", "불안", "평온"), nodeIds,
                "키워드 사전 삽입 순서대로 결정론적으로 노드가 생성된다");

        MindNode boss = graph.getNodes().get(0);
        assertEquals("STRESSOR", boss.getGroup());
        assertEquals("NEGATIVE", boss.getSentiment());
        assertEquals(2.0, boss.getIntensity(), 0.0001, "'상사'가 본문에 2번 등장");

        // 링크: STRESSOR(상사) → TRIGGERS → {불안, 평온} = 2
        //       COPING(운동) → MITIGATES → {불안, 평온} = 2
        // 총 4개
        assertEquals(4, graph.getLinks().size());

        List<String> linkSig = graph.getLinks().stream()
                .map(l -> l.getSource() + "-" + l.getRelationType() + "->" + l.getTarget())
                .collect(Collectors.toList());
        assertEquals(List.of(
                "상사-TRIGGERS->불안",
                "상사-TRIGGERS->평온",
                "운동-MITIGATES->불안",
                "운동-MITIGATES->평온"
        ), linkSig);
    }

    @Test
    void sameInputProducesSameOutput() {
        String content = "엄마와 통화하니 행복했다.";
        MindGraph a = extractor.extract(content);
        MindGraph b = extractor.extract(content);
        assertEquals(a.getNodes().size(), b.getNodes().size());
        assertEquals(a.getNodes().get(0).getId(), b.getNodes().get(0).getId());
    }

    @Test
    void noKeywordsYieldsEmptyGraph() {
        MindGraph graph = extractor.extract("특별한 일 없는 하루였다.");
        assertTrue(graph.getNodes().isEmpty());
        assertTrue(graph.getLinks().isEmpty());
    }
}
