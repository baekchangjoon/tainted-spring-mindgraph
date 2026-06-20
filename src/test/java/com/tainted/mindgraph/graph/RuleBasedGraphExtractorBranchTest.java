package com.tainted.mindgraph.graph;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * RuleBasedGraphExtractor 의 규칙/분기를 표 기반으로 폭넓게 검증한다.
 * 기존 RuleBasedGraphExtractorTest 를 보완(중복 없이 미커버 분기를 채움).
 */
class RuleBasedGraphExtractorBranchTest {

    private final RuleBasedGraphExtractor extractor = new RuleBasedGraphExtractor();

    @ParameterizedTest(name = "[{index}] \"{0}\" -> group={1}, sentiment={2}")
    @CsvSource({
            "상사,   STRESSOR,         NEGATIVE",
            "회사,   STRESSOR,         NEGATIVE",
            "가족,   SUPPORTER,        POSITIVE",
            "엄마,   SUPPORTER,        POSITIVE",
            "아빠,   SUPPORTER,        POSITIVE",
            "친구,   SUPPORTER,        POSITIVE",
            "운동,   COPING_MECHANISM, POSITIVE",
            "산책,   COPING_MECHANISM, POSITIVE",
            "노래방, COPING_MECHANISM, POSITIVE",
            "우울,   EMOTION,          NEGATIVE",
            "불안,   EMOTION,          NEGATIVE",
            "분노,   EMOTION,          NEGATIVE",
            "평온,   EMOTION,          POSITIVE",
            "행복,   EMOTION,          POSITIVE"
    })
    void everyDictionaryKeywordMapsToItsGroupAndSentiment(String keyword, String group, String sentiment) {
        MindGraph graph = extractor.extract("오늘은 " + keyword + " 키워드가 있었다.");

        assertEquals(1, graph.getNodes().size(), "단일 키워드는 노드 1개를 만든다");
        MindNode node = graph.getNodes().get(0);
        assertEquals(keyword, node.getId());
        assertEquals(group, node.getGroup());
        assertEquals(sentiment, node.getSentiment());
        assertEquals(1.0, node.getIntensity(), 0.0001, "1회 등장 -> intensity 1");
    }

    @ParameterizedTest
    @NullAndEmptySource
    void nullOrEmptyContentYieldsEmptyGraph(String content) {
        MindGraph graph = extractor.extract(content);
        assertTrue(graph.getNodes().isEmpty());
        assertTrue(graph.getLinks().isEmpty());
    }

    @ParameterizedTest(name = "{0}회 등장 -> intensity {1}")
    @CsvSource({
            "1, 1.0",
            "3, 3.0",
            "5, 5.0",
            "6, 5.0",   // INTENSITY_CAP=5 상한
            "10, 5.0"
    })
    void intensityCountsOccurrencesUpToCap(int occurrences, double expectedIntensity) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < occurrences; i++) {
            sb.append("불안 ");
        }
        MindGraph graph = extractor.extract(sb.toString());
        assertEquals(1, graph.getNodes().size());
        assertEquals(expectedIntensity, graph.getNodes().get(0).getIntensity(), 0.0001);
    }

    @Test
    void stressorTriggersAllEmotions() {
        // 상사(STRESSOR) + 불안 + 평온 -> 2개 EMOTION 으로 TRIGGERS 링크 2개
        MindGraph graph = extractor.extract("상사 때문에 불안했지만 평온했다.");
        List<String> sigs = signatures(graph);
        assertTrue(sigs.contains("상사-TRIGGERS->불안"));
        assertTrue(sigs.contains("상사-TRIGGERS->평온"));
        assertEquals(2, graph.getLinks().size());
    }

    @Test
    void copingMechanismMitigatesAllEmotions() {
        MindGraph graph = extractor.extract("운동을 하니 우울과 분노가 가셨다.");
        List<String> sigs = signatures(graph);
        assertTrue(sigs.contains("운동-MITIGATES->우울"));
        assertTrue(sigs.contains("운동-MITIGATES->분노"));
        assertEquals(2, graph.getLinks().size());
    }

    @Test
    void supporterAssociatedWithAllEmotions() {
        MindGraph graph = extractor.extract("엄마 덕분에 행복했다.");
        List<String> sigs = signatures(graph);
        assertEquals(List.of("엄마-ASSOCIATED_WITH->행복"), sigs);
    }

    @Test
    void emotionOnlyTextProducesNodesButNoLinks() {
        // EMOTION 만 있으면 relationFor 가 모두 null -> 링크 0
        MindGraph graph = extractor.extract("그냥 우울하고 불안한 하루.");
        assertEquals(2, graph.getNodes().size());
        assertTrue(graph.getLinks().isEmpty(), "관계 소스 노드가 없으면 링크는 비어야 한다");
    }

    @Test
    void nonEmotionTextWithoutEmotionProducesNoLinks() {
        // STRESSOR/SUPPORTER/COPING 있지만 EMOTION 없음 -> 링크 0 (내부 for-emotions 루프가 비어 있음)
        MindGraph graph = extractor.extract("상사와 회사, 그리고 운동.");
        assertEquals(3, graph.getNodes().size());
        assertTrue(graph.getLinks().isEmpty());
    }

    @Test
    void nodesFollowDictionaryInsertionOrderNotTextOrder() {
        // 본문 순서는 평온->상사 지만, 사전 삽입 순서(상사 먼저, EMOTION 마지막)를 따른다.
        MindGraph graph = extractor.extract("평온한데도 상사 생각.");
        List<String> ids = graph.getNodes().stream().map(MindNode::getId).collect(Collectors.toList());
        assertEquals(List.of("상사", "평온"), ids);
    }

    @ParameterizedTest
    @ValueSource(strings = {"특별한 일 없는 하루였다.", "abcdef", "12345"})
    void contentWithoutKeywordsYieldsEmptyGraph(String content) {
        MindGraph graph = extractor.extract(content);
        assertTrue(graph.getNodes().isEmpty());
        assertTrue(graph.getLinks().isEmpty());
    }

    @Test
    void fullGraphLinksAreCartesianAcrossAllRelationSources() {
        // 상사(STRESSOR) + 운동(COPING) + 엄마(SUPPORTER) + 불안 + 평온(2 EMOTION)
        // 링크 = 3 소스 * 2 감정 = 6
        MindGraph graph = extractor.extract("상사와 운동과 엄마, 불안과 평온.");
        assertEquals(5, graph.getNodes().size());
        assertEquals(6, graph.getLinks().size());
    }

    private List<String> signatures(MindGraph graph) {
        return graph.getLinks().stream()
                .map(l -> l.getSource() + "-" + l.getRelationType() + "->" + l.getTarget())
                .collect(Collectors.toList());
    }
}
