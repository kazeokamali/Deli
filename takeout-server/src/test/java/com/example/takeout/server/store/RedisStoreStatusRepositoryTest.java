package com.example.takeout.server.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.takeout.model.store.StoreStatus;
import com.example.takeout.server.shared.StoreStatusProperties;
import com.example.takeout.server.store.internal.RedisStoreStatusRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

@ExtendWith(MockitoExtension.class)
class RedisStoreStatusRepositoryTest {
    private static final String KEY = "takeout:test:store:status";

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private RedisStoreStatusRepository repository;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        repository = new RedisStoreStatusRepository(
                redisTemplate,
                new StoreStatusProperties(KEY, StoreStatus.OPEN)
        );
    }

    @Test
    void shouldReadExistingStatus() {
        when(valueOperations.get(KEY)).thenReturn("CLOSED");

        assertEquals(StoreStatus.CLOSED, repository.get());
    }

    @Test
    void shouldInitializeMissingStatusWithoutOverwritingConcurrentValue() {
        when(valueOperations.get(KEY)).thenReturn(null, "CLOSED");

        assertEquals(StoreStatus.CLOSED, repository.get());
        verify(valueOperations).setIfAbsent(KEY, "OPEN");
    }

    @Test
    void shouldWriteStatus() {
        repository.set(StoreStatus.CLOSED);

        verify(valueOperations).set(KEY, "CLOSED");
    }
}
