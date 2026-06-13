package com.tainted.mindgraph.graph;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 결정론적 규칙기반 마음 그래프 추출기. LLM 없음.
 *
 * 고정 키워드 사전(삽입 순서 보장 LinkedHashMap)을 본문에서 contains 로 스캔하여
 * 매칭된 키워드마다 노드를 1개 만든다. intensity = 본문 내 등장 횟수(INTENSITY_CAP 상한).
 *
 * 링크 규칙(모두 결정론):
 *   STRESSOR          → TRIGGERS        → 모든 EMOTION
 *   COPING_MECHANISM  → MITIGATES       → 모든 EMOTION
 *   SUPPORTER         → ASSOCIATED_WITH → 모든 EMOTION
 *
 * 같은 본문 → 항상 같은 노드/링크(순서 포함).
 */
@Component
public class RuleBasedGraphExtractor {

    private static final double INTENSITY_CAP = 5.0;

    /** 키워드 → 분류 정의. 삽입 순서가 곧 노드 산출 순서. */
    private static final Map<String, Rule> DICTIONARY = buildDictionary();

    private static Map<String, Rule> buildDictionary() {
        Map<String, Rule> m = new LinkedHashMap<>();
        // STRESSOR (부정)
        m.put("상사", new Rule("STRESSOR", "NEGATIVE"));
        m.put("회사", new Rule("STRESSOR", "NEGATIVE"));
        // SUPPORTER (긍정)
        m.put("가족", new Rule("SUPPORTER", "POSITIVE"));
        m.put("엄마", new Rule("SUPPORTER", "POSITIVE"));
        m.put("아빠", new Rule("SUPPORTER", "POSITIVE"));
        m.put("친구", new Rule("SUPPORTER", "POSITIVE"));
        // COPING_MECHANISM (긍정)
        m.put("운동", new Rule("COPING_MECHANISM", "POSITIVE"));
        m.put("산책", new Rule("COPING_MECHANISM", "POSITIVE"));
        m.put("노래방", new Rule("COPING_MECHANISM", "POSITIVE"));
        // EMOTION (단어별 감정)
        m.put("우울", new Rule("EMOTION", "NEGATIVE"));
        m.put("불안", new Rule("EMOTION", "NEGATIVE"));
        m.put("분노", new Rule("EMOTION", "NEGATIVE"));
        m.put("평온", new Rule("EMOTION", "POSITIVE"));
        m.put("행복", new Rule("EMOTION", "POSITIVE"));
        return m;
    }

    public MindGraph extract(String content) {
        List<MindNode> nodes = new ArrayList<>();
        if (content == null || content.isEmpty()) {
            return new MindGraph(nodes, new ArrayList<>());
        }

        for (Map.Entry<String, Rule> entry : DICTIONARY.entrySet()) {
            String keyword = entry.getKey();
            int count = countOccurrences(content, keyword);
            if (count > 0) {
                double intensity = Math.min(count, INTENSITY_CAP);
                Rule rule = entry.getValue();
                nodes.add(new MindNode(keyword, rule.group, intensity, rule.sentiment));
            }
        }

        List<MindLink> links = buildLinks(nodes);
        return new MindGraph(nodes, links);
    }

    private List<MindLink> buildLinks(List<MindNode> nodes) {
        List<MindLink> links = new ArrayList<>();
        List<MindNode> emotions = new ArrayList<>();
        for (MindNode n : nodes) {
            if ("EMOTION".equals(n.getGroup())) {
                emotions.add(n);
            }
        }
        for (MindNode n : nodes) {
            String relation = relationFor(n.getGroup());
            if (relation == null) {
                continue;
            }
            for (MindNode emotion : emotions) {
                links.add(new MindLink(n.getId(), emotion.getId(), relation));
            }
        }
        return links;
    }

    private String relationFor(String group) {
        if ("STRESSOR".equals(group)) {
            return "TRIGGERS";
        }
        if ("COPING_MECHANISM".equals(group)) {
            return "MITIGATES";
        }
        if ("SUPPORTER".equals(group)) {
            return "ASSOCIATED_WITH";
        }
        return null;
    }

    private int countOccurrences(String content, String keyword) {
        int count = 0;
        int from = 0;
        while (true) {
            int idx = content.indexOf(keyword, from);
            if (idx < 0) {
                break;
            }
            count++;
            from = idx + keyword.length();
        }
        return count;
    }

    private static final class Rule {
        final String group;
        final String sentiment;

        Rule(String group, String sentiment) {
            this.group = group;
            this.sentiment = sentiment;
        }
    }
}
