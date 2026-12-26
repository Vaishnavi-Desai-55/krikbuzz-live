package com.krikbuzz.live.websocket;

import com.krikbuzz.live.exception.ApiException;
import com.krikbuzz.live.service.MatchService;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.json.JsonMapper;

/** The WebSocket hub for this instance. */
@Component
public class MatchSocketHandler extends TextWebSocketHandler {
    private final Map<String, ClientConnection> clients = new ConcurrentHashMap<>();
    private final MatchService matches;
    private final JsonMapper json;

    public MatchSocketHandler(MatchService matches, JsonMapper json) {
        this.matches = matches;
        this.json = json;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        var params = UriComponentsBuilder.fromUri(session.getUri()).build().getQueryParams();
        String matchId = params.getFirst("matchId");
        long since;
        long latest;
        try {
            since = Long.parseLong(params.getFirst("since") == null ? "0" : params.getFirst("since"));
            latest = matches.require(matchId == null ? "" : matchId).getLastSeq();
        } catch (NumberFormatException | ApiException e) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }
        var client = new ClientConnection(session, matchId, Math.clamp(since, 0, latest), matches, json);
        clients.put(session.getId(), client); // register BEFORE replay so no live ball is lost
        client.start();
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        ClientConnection client = clients.remove(session.getId());
        if (client != null) client.stop();
    }

    public void broadcast(LiveEvent event) {
        for (ClientConnection c : clients.values()) {
            if (c.matchId().equals(event.matchId())) c.offer(event);
        }
    }
}
