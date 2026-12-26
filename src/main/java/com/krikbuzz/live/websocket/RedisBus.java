package com.krikbuzz.live.websocket;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.PatternTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Carries events between instances. Local fans are served directly, so Redis being down never stops them. */
@Component
public class RedisBus {
    record Envelope(String origin, LiveEvent event) {}

    private static final Logger log = LoggerFactory.getLogger(RedisBus.class);
    private final String instanceId = UUID.randomUUID().toString();
    private final ExecutorService publisher = Executors.newSingleThreadExecutor();
    private final RedisConnectionFactory factory;
    private final StringRedisTemplate redis;
    private final MatchSocketHandler hub;
    private final JsonMapper json;
    private final boolean enabled;
    private volatile RedisMessageListenerContainer container;

    public RedisBus(RedisConnectionFactory factory, StringRedisTemplate redis, MatchSocketHandler hub,
                    JsonMapper json, @Value("${app.redis.enabled}") boolean enabled) {
        this.factory = factory;
        this.redis = redis;
        this.hub = hub;
        this.json = json;
        this.enabled = enabled;
    }

    public boolean isUp() { return container != null; }

    @Scheduled(fixedDelay = 10_000)
    void connect() {
        if (!enabled || container != null) return;
        var c = new RedisMessageListenerContainer();
        try {
            c.setConnectionFactory(factory);
            c.addMessageListener((message, pattern) -> {
                var envelope = json.readValue(new String(message.getBody(), StandardCharsets.UTF_8), Envelope.class);
                if (!instanceId.equals(envelope.origin())) hub.broadcast(envelope.event()); // skip our own
            }, new PatternTopic("krikbuzz:match:*"));
            c.afterPropertiesSet();
            c.start();
            container = c;
            log.info("Redis Pub/Sub connected");
        } catch (Exception e) {
            log.warn("Redis unavailable; running single-instance. Retrying in 10s");
            try {
                c.destroy();
            } catch (Exception ignored) {
                // nothing to clean up
            }
        }
    }

    void publish(LiveEvent event) {
        if (!isUp()) return;
        publisher.execute(() -> {
            try {
                redis.convertAndSend("krikbuzz:match:" + event.matchId(),
                        json.writeValueAsString(new Envelope(instanceId, event)));
            } catch (RuntimeException e) {
                log.warn("Redis publish failed: {}", e.getClass().getSimpleName());
            }
        });
    }
}
