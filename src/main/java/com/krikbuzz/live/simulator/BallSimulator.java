package com.krikbuzz.live.simulator;

import com.krikbuzz.live.dto.MatchDtos.BallDto;
import com.krikbuzz.live.service.CommentaryService;
import com.krikbuzz.live.service.MatchService;
import com.krikbuzz.live.websocket.EventPublisher;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Run with SIMULATOR_ENABLED=true on exactly one instance. */
@Component
public class BallSimulator {
    private final MatchService matches;
    private final EventPublisher publisher;
    private final CommentaryService commentary;
    private final boolean enabled;

    public BallSimulator(MatchService matches, EventPublisher publisher, CommentaryService commentary,
                         @Value("${app.simulator.enabled}") boolean enabled) {
        this.matches = matches;
        this.publisher = publisher;
        this.commentary = commentary;
        this.enabled = enabled;
    }

    @Scheduled(fixedRateString = "${app.simulator.interval-ms}", initialDelay = 3000)
    void tick() {
        if (!enabled) return;
        try {
            bowl("demo");
        } catch (RuntimeException e) {
            LoggerFactory.getLogger(getClass()).warn("Simulator tick failed: {}", e.getMessage());
        }
    }

    public BallDto bowl(String matchId) {
        var result = matches.bowl(matchId); // committed when this returns
        BallDto ball = result.ball();
        publisher.publish(matchId, "ball", ball.seq(), ball);
        commentary.onBall(ball);
        if (result.inningsEnded()) commentary.onInningsEnd(ball);
        return ball;
    }
}
