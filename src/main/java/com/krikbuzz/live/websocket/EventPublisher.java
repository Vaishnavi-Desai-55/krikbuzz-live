package com.krikbuzz.live.websocket;

import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Call only after the database transaction has committed. */
@Component
public class EventPublisher {
    private final MatchSocketHandler hub;
    private final RedisBus bus;
    private final JsonMapper json;

    public EventPublisher(MatchSocketHandler hub, RedisBus bus, JsonMapper json) {
        this.hub = hub;
        this.bus = bus;
        this.json = json;
    }

    public void publish(String matchId, String type, Long seq, Object payload) {
        var event = new LiveEvent(matchId, type, seq, json.writeValueAsString(payload));
        hub.broadcast(event);
        bus.publish(event);
    }
}
