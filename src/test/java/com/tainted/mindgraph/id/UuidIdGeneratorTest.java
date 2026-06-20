package com.tainted.mindgraph.id;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

class UuidIdGeneratorTest {

    private final UuidIdGenerator generator = new UuidIdGenerator();

    @Test
    void generatesParseableUuid() {
        String id = generator.newId();
        assertDoesNotThrow(() -> UUID.fromString(id), "newId 는 유효한 UUID 문자열이어야 한다");
    }

    @Test
    void generatesUniqueIdsAcrossCalls() {
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            ids.add(generator.newId());
        }
        assertEquals(1000, ids.size(), "1000회 호출은 모두 고유해야 한다");
    }
}
