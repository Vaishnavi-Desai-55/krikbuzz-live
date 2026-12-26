package com.krikbuzz.live.service;

import com.krikbuzz.live.dto.FanDtos.*;
import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.Prediction;
import com.krikbuzz.live.exception.ApiException;
import com.krikbuzz.live.repository.*;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PredictionService {
    private final MatchRepository matches;
    private final PredictionRepository predictions;
    private final UserRepository users;
    private final int maxOvers;

    public PredictionService(MatchRepository matches, PredictionRepository predictions, UserRepository users,
                             @Value("${app.match.overs}") int maxOvers) {
        this.matches = matches;
        this.predictions = predictions;
        this.users = users;
        this.maxOvers = maxOvers;
    }

    @Transactional
    public PredictionDto predict(String matchId, Long userId, PredictionRequest r) {
        // Same lock as bowling, so an over cannot start while we are saving.
        Match m = matches.lockById(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found"));
        if (r.over() > maxOvers) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Over must be between 1 and " + maxOvers);
        }
        boolean started = r.innings() < m.getInnings() || (r.innings() == m.getInnings()
                && (r.over() < m.getOverNo() || (r.over() == m.getOverNo() && m.getBallsInOver() > 0)));
        if (started) {
            throw new ApiException(HttpStatus.CONFLICT, "Predictions for this over are locked");
        }
        if (predictions.existsByUserIdAndMatchIdAndCycleAndInningsAndOverNo(
                userId, matchId, m.getCycle(), r.innings(), r.over())) {
            throw new ApiException(HttpStatus.CONFLICT, "You already predicted this over");
        }
        var user = users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User no longer exists"));
        Prediction p = predictions.save(
                new Prediction(user, matchId, m.getCycle(), r.innings(), r.over(), r.bucket()));
        return new PredictionDto(p.getId(), matchId, r.innings(), r.over(), r.bucket());
    }

    public LeaderboardResponse leaderboard(String matchId) {
        if (!matches.existsById(matchId)) throw new ApiException(HttpStatus.NOT_FOUND, "Match not found");
        List<LeaderboardEntry> out = new ArrayList<>();
        for (Object[] row : predictions.leaderboard(matchId)) {
            out.add(new LeaderboardEntry(out.size() + 1, (Long) row[0], (String) row[1],
                    ((Number) row[2]).longValue()));
        }
        return new LeaderboardResponse(out);
    }
}
