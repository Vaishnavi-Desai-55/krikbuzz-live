package com.krikbuzz.live.websocket;

import com.krikbuzz.live.dto.MatchDtos.BallDto;
import com.krikbuzz.live.service.MatchService;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.slf4j.LoggerFactory;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.json.JsonMapper;

/**
 * One virtual thread per fan: it replays from the database first, then drains the live queue.
 * Only this thread writes to the socket, so a slow fan never delays anyone else.
 */
class ClientConnection implements Runnable {
    private final WebSocketSession session;
    private final String matchId;
    private final MatchService matches;
    private final JsonMapper json;
    private final BlockingQueue<LiveEvent> queue = new LinkedBlockingQueue<>(2000);
    private volatile Thread worker;
    private long lastSeq;

    ClientConnection(WebSocketSession session, String matchId, long since, MatchService matches, JsonMapper json) {
        this.session = session;
        this.matchId = matchId;
        this.lastSeq = since;
        this.matches = matches;
        this.json = json;
    }

    String matchId() { return matchId; }

    void start() { worker = Thread.ofVirtual().start(this); }

    void offer(LiveEvent event) {
        if (!queue.offer(event)) close(); // too far behind: client reconnects with its last seq
    }

    void stop() {
        if (worker != null) worker.interrupt();
    }

    @Override
    public void run() {
        try {
            replay();
            while (session.isOpen()) {
                LiveEvent e = queue.take();
                if (e.seq() == null) {
                    send(e.json());
                } else if (e.seq() > lastSeq + 1) {
                    replay(); // gap (missed or out-of-order event): the database is the truth
                } else if (e.seq() == lastSeq + 1) {
                    send(e.json());
                    lastSeq = e.seq();
                } // else already sent during replay
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException e) {
            LoggerFactory.getLogger(getClass()).debug("Closing socket: {}", e.getMessage());
            close();
        }
    }

    private void replay() throws IOException {
        List<BallDto> page;
        do {
            page = matches.ballsSince(matchId, lastSeq, 500);
            for (BallDto ball : page) {
                send(json.writeValueAsString(ball));
                lastSeq = ball.seq();
            }
        } while (page.size() == 500);
    }

    private void send(String payload) throws IOException {
        session.sendMessage(new TextMessage(payload));
    }

    private void close() {
        try {
            session.close(CloseStatus.SESSION_NOT_RELIABLE);
        } catch (IOException ignored) {
            // already gone
        }
        stop();
    }
}
