package com.krikbuzz.live.dto;

import com.krikbuzz.live.entity.Ball;
import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.util.Cricket;
import java.time.Instant;
import java.util.List;

public final class MatchDtos {
    private MatchDtos() {}

    public record Score(int runs, int wickets, String overs, double runRate, Integer target) {
        static Score of(int runs, int wickets, int legalBalls, int target) {
            return new Score(runs, wickets, Cricket.overs(legalBalls), Cricket.runRate(runs, legalBalls),
                    target == 0 ? null : target);
        }
    }

    public record MatchDto(String id, String name, String teamA, String teamB, String status, int game,
                           int innings, int currentOver, boolean currentOverStarted, long lastSeq, Score score) {
        public static MatchDto of(Match m) {
            return new MatchDto(m.getId(), m.getName(), m.getTeamA(), m.getTeamB(), "LIVE", m.getCycle(),
                    m.getInnings(), m.getOverNo(), m.getBallsInOver() > 0, m.getLastSeq(),
                    Score.of(m.getRuns(), m.getWickets(), m.getLegalBalls(), m.getTarget()));
        }
    }

    public record BallDto(String type, String matchId, long seq, int game, int innings, int over, int ball,
                          String deliveryType, boolean legal, int runs, int runsBatter, int extras, boolean wicket,
                          String batter, String bowler, Score score, String commentary, Instant timestamp) {
        public static BallDto of(Ball b, String commentary) {
            return new BallDto("ball", b.getMatchId(), b.getSeq(), b.getCycle(), b.getInnings(), b.getOverNo(),
                    b.getBallNo(), b.getDeliveryType().name(), b.getDeliveryType().isLegal(), b.total(),
                    b.getRunsBatter(), b.getExtraRuns(), b.isWicket(), b.getBatter(), b.getBowler(),
                    Score.of(b.getScoreRuns(), b.getScoreWickets(), b.getLegalBalls(), b.getTarget()),
                    commentary, b.getCreatedAt());
        }
    }

    public record BallsResponse(List<BallDto> balls) {}
    public record MatchesResponse(List<MatchDto> matches) {}
}
