package com.krikbuzz.live;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.net.http.*;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ApiIntegrationTest {
    @Value("${local.server.port}") int port;
    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    record Reply(int status, JsonNode body) {}

    private Reply call(String method, String path, String token, String body) throws Exception {
        var req = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body));
        if (token != null) req.header("Authorization", "Bearer " + token);
        var res = http.send(req.build(), HttpResponse.BodyHandlers.ofString());
        return new Reply(res.statusCode(), json.readTree(res.body()));
    }

    private String signup() throws Exception {
        Reply r = call("POST", "/api/auth/signup", null,
                "{\"name\":\"Fan\",\"email\":\"%s@test.com\",\"password\":\"Password123\",\"role\":\"ADMIN\"}"
                        .formatted(UUID.randomUUID()));
        assertEquals(201, r.status());
        assertEquals("FAN", r.body().path("user").path("role").asString(""));
        return r.body().path("token").asString("");
    }

    private String admin() throws Exception {
        return call("POST", "/api/auth/login", null,
                "{\"email\":\"admin@test.com\",\"password\":\"AdminPass123\"}").body().path("token").asString("");
    }

    private void bowl(String token, int times) throws Exception {
        for (int i = 0; i < times; i++) {
            assertEquals(200, call("POST", "/api/matches/demo/simulate", token, null).status());
        }
    }

    @Test
    void authAndRoles() throws Exception {
        assertEquals(401, call("POST", "/api/matches/demo/chat", null, "{\"text\":\"hi\"}").status());
        assertEquals(401, call("POST", "/api/matches/demo/chat", "bad.token", "{\"text\":\"hi\"}").status());
        assertEquals(403, call("POST", "/api/matches/demo/simulate", signup(), null).status());
    }

    @Test
    void sequenceScorePredictionsAndReplay() throws Exception {
        String fan = signup();
        JsonNode match = call("GET", "/api/matches/demo", null, null).body();
        int over = match.path("currentOver").asInt(1) + 1;
        String prediction = "{\"innings\":%d,\"over\":%d,\"bucket\":\"6-10\"}"
                .formatted(match.path("innings").asInt(1), over);
        assertEquals(201, call("POST", "/api/matches/demo/predictions", fan, prediction).status());
        assertEquals(409, call("POST", "/api/matches/demo/predictions", fan, prediction).status());

        bowl(admin(), 30);
        assertEquals(409, call("POST", "/api/matches/demo/predictions", signup(), prediction).status());

        JsonNode balls = call("GET", "/api/matches/demo/balls?since=0", null, null).body().path("balls");
        long expectedSeq = 1;
        int runs = 0;
        for (JsonNode b : balls) {
            assertEquals(expectedSeq++, b.path("seq").asLong(0));
            runs += b.path("runs").asInt(0);
            if (b.path("innings").asInt(0) == 1) assertEquals(runs, b.path("score").path("runs").asInt(-1));
        }

        JsonNode board = call("GET", "/api/matches/demo/leaderboard", null, null).body().path("leaderboard");
        assertTrue(List.of(0, 3, 10).contains(board.path(0).path("points").asInt(-1)));

        assertReplay(balls.size());
    }

    private void assertReplay(int total) throws Exception {
        BlockingQueue<String> received = new LinkedBlockingQueue<>();
        var listener = new WebSocket.Listener() {
            private final StringBuilder buffer = new StringBuilder();

            @Override
            public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
                buffer.append(data);
                if (last) {
                    received.add(buffer.toString());
                    buffer.setLength(0);
                }
                ws.request(1);
                return null;
            }
        };
        var ws = http.newWebSocketBuilder()
                .buildAsync(URI.create("ws://localhost:" + port + "/ws?matchId=demo&since=5"), listener).join();
        long expected = 6;
        while (expected <= total) {
            String message = received.poll(5, TimeUnit.SECONDS);
            assertNotNull(message, "missing ball " + expected);
            JsonNode node = json.readTree(message);
            if ("ball".equals(node.path("type").asString(""))) assertEquals(expected++, node.path("seq").asLong(0));
        }
        ws.abort();
    }

    @Test
    void chatModerationRateLimitAndAsk() throws Exception {
        String fan = signup();
        assertEquals(422, call("POST", "/api/matches/demo/chat", fan, "{\"text\":\"you idiot\"}").status());
        for (int i = 0; i < 4; i++) {
            assertEquals(201, call("POST", "/api/matches/demo/chat", fan, "{\"text\":\"great six\"}").status());
        }
        assertEquals(429, call("POST", "/api/matches/demo/chat", fan, "{\"text\":\"great six\"}").status());

        bowl(admin(), 3);
        Reply r = call("POST", "/api/matches/demo/ask", fan, "{\"question\":\"What is the weather?\"}");
        assertTrue(r.body().path("answer").asString("").contains("not available"));
    }
}
