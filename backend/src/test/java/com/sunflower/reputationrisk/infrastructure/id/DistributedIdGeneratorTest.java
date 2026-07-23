package com.sunflower.reputationrisk.infrastructure.id;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DistributedIdGeneratorTest {
    @Test
    void producesPositiveMonotonicAndUniqueIds() {
        DistributedIdGenerator generator = new DistributedIdGenerator(7);
        long previous = generator.nextId();
        Set<Long> ids = new HashSet<>();
        ids.add(previous);
        for (int index = 0; index < 10_000; index++) {
            long next = generator.nextId();
            assertTrue(next > previous);
            assertTrue(ids.add(next));
            previous = next;
        }
    }

    @Test
    void includesWorkerIdInTheGeneratedValue() {
        long first = new DistributedIdGenerator(1).nextId();
        long second = new DistributedIdGenerator(2).nextId();
        assertNotEquals(first, second);
    }

    @Test
    void reservesOfflineMockWorkerId() {
        assertThrows(IllegalArgumentException.class, () -> new DistributedIdGenerator(DistributedIdGenerator.MOCK_WORKER_ID));
    }

    @Test
    void roundTripsReadablePublicIdentifiers() {
        long id = new DistributedIdGenerator(4).nextId();
        String identifier = PublicIdCodec.encode("OPN", "WEIBO", id);
        assertTrue(identifier.startsWith("OPN-WEIBO-"));
        assertEquals(id, PublicIdCodec.decode(identifier));
    }

    @Test
    void roundTripsTwoLetterWorkOrderIdentifier() {
        long id = new DistributedIdGenerator(5).nextId();
        assertEquals(id, PublicIdCodec.decode(PublicIdCodec.encode("WO", null, id)));
    }
}
