package com.corplearning.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class DashboardCacheService {

    private static final Logger log = LoggerFactory.getLogger(DashboardCacheService.class);

    private final ObjectMapper objectMapper;
    private final Optional<StringRedisTemplate> redis;
    private final ConcurrentHashMap<String, CachedEntry> memory = new ConcurrentHashMap<>();

    @Value("${corp-learning.redis.enabled:false}")
    private boolean redisEnabled;

    @Value("${corp-learning.redis.dashboard-ttl-seconds:60}")
    private long ttlSeconds;

    public DashboardCacheService(ObjectMapper objectMapper,
                                 org.springframework.beans.factory.ObjectProvider<StringRedisTemplate> redis) {
        this.objectMapper = objectMapper;
        this.redis = Optional.ofNullable(redis.getIfAvailable());
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getOrLoad(String key, java.util.function.Supplier<Map<String, Object>> loader) {
        if (redisEnabled && redis.isPresent()) {
            try {
                String cached = redis.get().opsForValue().get(key);
                if (cached != null) {
                    log.debug("Dashboard cache hit (redis): {}", key);
                    return objectMapper.readValue(cached, Map.class);
                }
            } catch (Exception ignored) {}
        } else {
            CachedEntry entry = memory.get(key);
            if (entry != null && !entry.isExpired()) {
                log.debug("Dashboard cache hit (memory): {}", key);
                return entry.value;
            }
        }
        Map<String, Object> loaded = loader.get();
        put(key, loaded);
        return loaded;
    }

    public void invalidateAll() {
        memory.clear();
        if (redisEnabled && redis.isPresent()) {
            try {
                var keys = redis.get().keys("dashboard:*");
                if (keys != null && !keys.isEmpty()) {
                    redis.get().delete(keys);
                }
            } catch (Exception ignored) {}
        }
    }

    private void put(String key, Map<String, Object> value) {
        if (redisEnabled && redis.isPresent()) {
            try {
                redis.get().opsForValue().set(key, objectMapper.writeValueAsString(value),
                        Duration.ofSeconds(ttlSeconds));
                return;
            } catch (Exception ignored) {}
        }
        memory.put(key, new CachedEntry(value, System.currentTimeMillis() + ttlSeconds * 1000));
    }

    private static final class CachedEntry {
        final Map<String, Object> value;
        final long expiresAtMs;

        CachedEntry(Map<String, Object> value, long expiresAtMs) {
            this.value = value;
            this.expiresAtMs = expiresAtMs;
        }

        boolean isExpired() {
            return System.currentTimeMillis() > expiresAtMs;
        }
    }
}
