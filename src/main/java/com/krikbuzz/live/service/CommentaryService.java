package com.krikbuzz.live.service;

import com.krikbuzz.live.dto.MatchDtos.BallDto;
import com.krikbuzz.live.entity.Ball;
import com.krikbuzz.live.entity.Commentary;
import com.krikbuzz.live.repository.BallRepository;
import com.krikbuzz.live.repository.CommentaryRepository;
import com.krikbuzz.live.util.MatchStats;
import com.krikbuzz.live.websocket.EventPublisher;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.regex.Pattern;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Runs off the live-feed thread. Falls back to a template so every ball gets a line. */
@Service
public class CommentaryService {
    private static final Pattern NUMBER = Pattern.compile("\\d+");
    private static final String SYSTEM = "You are a cricket commentator. Write one short line (max 20 words) using "
            + "only the facts given. Do not add any number, name, statistic or event that is not in the facts.";

    private final java.util.concurrent.ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final Semaphore inFlight = new Semaphore(4);
    private final GeminiClient gemini;
    private final CommentaryRepository commentary;
    private final BallRepository balls;
    private final EventPublisher publisher;
    private final int perMinute;
    private long minute;
    private int used;

    public CommentaryService(GeminiClient gemini, CommentaryRepository commentary, BallRepository balls,
                             EventPublisher publisher,
                             @Value("${app.commentary.ai-per-minute}") int perMinute) {
        this.gemini = gemini;
        this.commentary = commentary;
        this.balls = balls;
        this.publisher = publisher;
        this.perMinute = perMinute;
    }

    public void onBall(BallDto b) {
        executor.execute(() -> safely(() -> {
            String event = b.wicket() ? "OUT" : b.deliveryType() + ", " + b.runs() + " run(s)";
            String facts = "Over %d, ball %d. %s bowling to %s. Result: %s."
                    .formatted(b.over(), b.ball(), b.bowler(), b.batter(), event);
            String template = "%d.%d %s to %s: %s".formatted(b.over() - 1, b.ball(), b.bowler(), b.batter(), event);
            var line = write(facts, template);
            commentary.save(new Commentary(b.matchId(), b.seq(), "BALL", line.getKey(), line.getValue()));
            publisher.publish(b.matchId(), "commentary", null, Map.of("type", "commentary",
                    "matchId", b.matchId(), "ballSeq", b.seq(), "text", line.getKey(), "source", line.getValue()));
        }));
    }

    /** G2: summary of the innings that has just ended, with three highlights. */
    public void onInningsEnd(BallDto last) {
        executor.execute(() -> safely(() -> {
            List<Ball> innings = balls.findByMatchIdAndCycleAndInningsOrderBySeq(
                    last.matchId(), last.game(), last.innings());
            MatchStats s = MatchStats.of(innings);
            List<String> highlights = List.of(s.topScorer(), s.bestBowler(),
                    "The innings had " + s.fours + " fours and " + s.sixes + " sixes.");
            String total = "Innings %d ended at %d for %d in %s overs.".formatted(last.innings(),
                    last.score().runs(), last.score().wickets(), last.score().overs());
            var line = write(total + " " + String.join(" ", highlights), total);
            commentary.save(new Commentary(last.matchId(), last.seq(), "SUMMARY",
                    line.getKey() + " Highlights: " + String.join(" ", highlights), line.getValue()));
            publisher.publish(last.matchId(), "summary", null, Map.of("type", "summary",
                    "matchId", last.matchId(), "text", line.getKey(), "highlights", highlights));
        }));
    }

    public List<String> summaries(String matchId) {
        return commentary.findTop10ByMatchIdAndKindOrderByBallSeqDesc(matchId, "SUMMARY")
                .stream().map(Commentary::getText).toList();
    }

    /** Returns text -> source. */
    private Map.Entry<String, String> write(String facts, String template) {
        if (gemini.enabled() && withinBudget() && inFlight.tryAcquire()) {
            try {
                String line = gemini.generate(SYSTEM, facts).lines().findFirst().orElse("");
                Set<String> allowed = numbers(facts);
                if (!line.isBlank() && line.length() <= 300 && allowed.containsAll(numbers(line))) {
                    return Map.entry(line, "AI");
                }
            } catch (GeminiClient.AiException e) {
                LoggerFactory.getLogger(getClass()).warn(e.getMessage());
            } finally {
                inFlight.release();
            }
        }
        return Map.entry(template, "TEMPLATE");
    }

    private synchronized boolean withinBudget() {
        long now = System.currentTimeMillis() / 60_000;
        if (now != minute) {
            minute = now;
            used = 0;
        }
        return used++ < perMinute;
    }

    private static Set<String> numbers(String s) {
        Set<String> out = new HashSet<>();
        NUMBER.matcher(s).results().forEach(r -> out.add(r.group()));
        return out;
    }

    private void safely(Runnable task) {
        try {
            task.run();
        } catch (RuntimeException e) {
            LoggerFactory.getLogger(getClass()).warn("Commentary task failed: {}", e.getMessage());
        }
    }
}
