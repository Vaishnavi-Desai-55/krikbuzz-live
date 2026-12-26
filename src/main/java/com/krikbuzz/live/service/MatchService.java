package com.krikbuzz.live.service;

import com.krikbuzz.live.dto.MatchDtos.BallDto;
import com.krikbuzz.live.dto.MatchDtos.MatchDto;
import com.krikbuzz.live.entity.*;
import com.krikbuzz.live.exception.ApiException;
import com.krikbuzz.live.repository.*;
import com.krikbuzz.live.simulator.DeliveryGenerator;
import com.krikbuzz.live.util.Cricket;
import com.krikbuzz.live.util.Teams;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MatchService {
    public record BowlResult(BallDto ball, boolean inningsEnded) {}

    private final MatchRepository matches;
    private final BallRepository balls;
    private final CommentaryRepository commentary;
    private final PredictionRepository predictions;
    private final DeliveryGenerator generator;
    private final int maxOvers;

    public MatchService(MatchRepository matches, BallRepository balls, CommentaryRepository commentary,
                        PredictionRepository predictions, DeliveryGenerator generator,
                        @Value("${app.match.overs}") int maxOvers) {
        this.matches = matches;
        this.balls = balls;
        this.commentary = commentary;
        this.predictions = predictions;
        this.generator = generator;
        this.maxOvers = maxOvers;
    }

    public List<MatchDto> all() {
        return matches.findAll().stream().map(MatchDto::of).toList();
    }

    public Match require(String id) {
        return matches.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found"));
    }

    public List<BallDto> ballsSince(String matchId, long since, int limit) {
        List<Ball> found = balls.findByMatchIdAndSeqGreaterThanOrderBySeq(matchId, since,
                limit <= 0 ? Limit.unlimited() : Limit.of(limit));
        if (found.isEmpty()) return List.of();
        Map<Long, String> lines = commentary
                .findByMatchIdAndKindAndBallSeqIn(matchId, "BALL", found.stream().map(Ball::getSeq).toList())
                .stream().collect(Collectors.toMap(Commentary::getBallSeq, Commentary::getText));
        return found.stream().map(b -> BallDto.of(b, lines.get(b.getSeq()))).toList();
    }

    /** Bowls one delivery. The row lock keeps sequence numbers unique and committed in order. */
    @Transactional
    public BowlResult bowl(String matchId) {
        Match m = matches.lockById(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found"));
        var d = generator.next();
        List<String> batting = m.getInnings() == 1 ? Teams.SQUAD_A : Teams.SQUAD_B;
        List<String> bowling = m.getInnings() == 1 ? Teams.SQUAD_B : Teams.SQUAD_A;
        String bowler = bowling.get(6 + (m.getOverNo() - 1) % 5);

        Ball ball = new Ball(m, m.nextSeq(), d.type(), d.runsBatter(), d.extraRuns(), d.wicket(),
                batting.get(m.getStriker()), bowler);
        m.addDelivery(ball.total(), d.wicket(), d.type().isLegal());
        ball.snapshot(m);
        balls.save(ball);

        boolean inningsEnded = m.getWickets() >= 10 || m.getLegalBalls() >= maxOvers * 6
                || (m.getInnings() == 2 && m.getRuns() >= m.getTarget());
        boolean overEnded = m.getLegalInOver() >= 6;

        if (overEnded || inningsEnded) scoreOver(m);

        if (inningsEnded) {
            m.endInnings();
        } else {
            if (d.wicket()) m.newBatter();
            else if (d.ran() % 2 == 1) m.swapStrike();
            if (overEnded) m.endOver();
        }
        return new BowlResult(BallDto.of(ball, null), inningsEnded);
    }

    private void scoreOver(Match m) {
        int runs = balls.findByMatchIdAndCycleAndInningsAndOverNo(m.getId(), m.getCycle(), m.getInnings(),
                m.getOverNo()).stream().mapToInt(Ball::total).sum();
        predictions.findByMatchIdAndCycleAndInningsAndOverNo(m.getId(), m.getCycle(), m.getInnings(), m.getOverNo())
                .forEach(p -> p.score(Cricket.points(p.getBucket(), runs)));
    }
}
