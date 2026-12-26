package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.Commentary;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommentaryRepository extends JpaRepository<Commentary, Long> {
    List<Commentary> findByMatchIdAndKindAndBallSeqIn(String matchId, String kind, Collection<Long> seqs);
    List<Commentary> findTop10ByMatchIdAndKindOrderByBallSeqDesc(String matchId, String kind);
}
