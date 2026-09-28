package com.example.takeout.server.store.internal;

import com.example.takeout.model.store.StoreStatus;
import com.example.takeout.server.shared.StoreStatusProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

@Repository
@ConditionalOnProperty(
        prefix = "app.store-status",
        name = "backend",
        havingValue = "redis",
        matchIfMissing = true
)
public class RedisStoreStatusRepository implements StoreStatusRepository {
    private final StringRedisTemplate redisTemplate;
    private final StoreStatusProperties properties;

    public RedisStoreStatusRepository(
            StringRedisTemplate redisTemplate,
            StoreStatusProperties properties
    ) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
    }

    @Override
    public StoreStatus get() {
        String value = redisTemplate.opsForValue().get(properties.redisKey());
        if (value != null) {
            return StoreStatus.valueOf(value);
        }

        redisTemplate.opsForValue().setIfAbsent(
                properties.redisKey(),
                properties.defaultStatus().name()
        );
        String initialized = redisTemplate.opsForValue().get(properties.redisKey());
        return initialized == null
                ? properties.defaultStatus()
                : StoreStatus.valueOf(initialized);
    }

    @Override
    public void set(StoreStatus status) {
        redisTemplate.opsForValue().set(properties.redisKey(), status.name());
    }
}
