package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.Prediction;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PredictionRepository extends JpaRepository<Prediction, Long> {
    boolean existsByUserIdAndMatchIdAndCycleAndInningsAndOverNo(
            Long userId, String matchId, int cycle, int innings, int overNo);

    List<Prediction> findByMatchIdAndCycleAndInningsAndOverNo(String matchId, int cycle, int innings, int overNo);

    /** Rows of [userId, name, points]. */
    @Query("""
            select u.id, u.name, coalesce(sum(p.points), 0) from Prediction p join p.user u
            where p.matchId = :matchId
            group by u.id, u.name
            order by coalesce(sum(p.points), 0) desc, u.name asc
            """)
    List<Object[]> leaderboard(@Param("matchId") String matchId);
}
