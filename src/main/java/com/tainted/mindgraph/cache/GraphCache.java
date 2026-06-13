package com.tainted.mindgraph.cache;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** 사용자별 최신 그래프 JSON 캐시. Redis 논리 DB 1(application.yml의 spring.redis.database). */
@Component
public class GraphCache {

    private static final String PREFIX = "mindgraph:latest:";

    private final StringRedisTemplate redis;

    public GraphCache(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** userId 의 최신 그래프 JSON 을 저장(덮어쓰기). */
    public void putLatest(String userId, String graphJson) {
        redis.opsForValue().set(PREFIX + userId, graphJson);
    }

    /** userId 의 최신 그래프 JSON 조회. 없으면 empty. */
    public Optional<String> getLatest(String userId) {
        return Optional.ofNullable(redis.opsForValue().get(PREFIX + userId));
    }
}
