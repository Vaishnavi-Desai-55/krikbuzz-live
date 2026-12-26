package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.Ball;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BallRepository extends JpaRepository<Ball, Long> {
    List<Ball> findByMatchIdAndSeqGreaterThanOrderBySeq(String matchId, long seq, Limit limit);
    List<Ball> findByMatchIdAndCycleOrderBySeq(String matchId, int cycle);
    List<Ball> findByMatchIdAndCycleAndInningsOrderBySeq(String matchId, int cycle, int innings);
    List<Ball> findByMatchIdAndCycleAndInningsAndOverNo(String matchId, int cycle, int innings, int overNo);
}
