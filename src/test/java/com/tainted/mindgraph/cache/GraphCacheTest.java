package com.tainted.mindgraph.cache;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Redis 키 접두사/조회 동작을 mock StringRedisTemplate 으로 검증. */
@ExtendWith(MockitoExtension.class)
class GraphCacheTest {

    @Mock private StringRedisTemplate redis;
    @Mock private ValueOperations<String, String> valueOps;

    @Test
    void putLatestWritesPrefixedKey() {
        when(redis.opsForValue()).thenReturn(valueOps);
        GraphCache cache = new GraphCache(redis);

        cache.putLatest("user-1", "{\"nodes\":[]}");

        verify(valueOps).set("mindgraph:latest:user-1", "{\"nodes\":[]}");
    }

    @Test
    void getLatestReturnsValueWhenPresent() {
        when(redis.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("mindgraph:latest:user-2")).thenReturn("{\"nodes\":[1]}");
        GraphCache cache = new GraphCache(redis);

        Optional<String> result = cache.getLatest("user-2");

        assertTrue(result.isPresent());
        assertEquals("{\"nodes\":[1]}", result.get());
    }

    @Test
    void getLatestReturnsEmptyWhenAbsent() {
        when(redis.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("mindgraph:latest:ghost")).thenReturn(null);
        GraphCache cache = new GraphCache(redis);

        assertFalse(cache.getLatest("ghost").isPresent());
    }
}
