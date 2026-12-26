package com.krikbuzz.live.service;

import com.krikbuzz.live.exception.ApiException;
import com.krikbuzz.live.websocket.RedisBus;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Sliding window. Shared through Redis when it is up, otherwise per instance. */
@Component
public class RateLimiter {
    private static final DefaultRedisScript<Long> SCRIPT = new DefaultRedisScript<>("""
            redis.call('ZREMRANGEBYSCORE', KEYS[1], 0, ARGV[1] - ARGV[2])
            if redis.call('ZCARD', KEYS[1]) >= tonumber(ARGV[3]) then return 0 end
            redis.call('ZADD', KEYS[1], ARGV[1], ARGV[4])
            redis.call('PEXPIRE', KEYS[1], ARGV[2])
            return 1
            """, Long.class);

    private final Map<String, Deque<Long>> local = new ConcurrentHashMap<>();
    private final StringRedisTemplate redis;
    private final RedisBus bus;

    public RateLimiter(StringRedisTemplate redis, RedisBus bus) {
        this.redis = redis;
        this.bus = bus;
    }

    public void check(String key, int max, Duration window) {
        if (!allow(key, max, window.toMillis())) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many requests, slow down");
        }
    }

    private boolean allow(String key, int max, long windowMs) {
        long now = System.currentTimeMillis();
        if (bus != null && bus.isUp()) {
            try {
                Long ok = redis.execute(SCRIPT, List.of("krikbuzz:rate:" + key), String.valueOf(now),
                        String.valueOf(windowMs), String.valueOf(max), UUID.randomUUID().toString());
                return ok != null && ok == 1;
            } catch (RuntimeException e) {
                LoggerFactory.getLogger(getClass()).warn("Redis rate limit failed, using memory");
            }
        }
        boolean[] ok = {false};
        local.compute(key, (k, q) -> {
            if (q == null) q = new ArrayDeque<>();
            while (!q.isEmpty() && now - q.peekFirst() >= windowMs) q.pollFirst();
            if (q.size() < max) {
                q.addLast(now);
                ok[0] = true;
            }
            return q;
        });
        return ok[0];
    }
}
