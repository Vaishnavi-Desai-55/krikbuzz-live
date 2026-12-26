package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.Match;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MatchRepository extends JpaRepository<Match, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(value = "SELECT * FROM matches WHERE id = :id FOR UPDATE",
       nativeQuery = true)
Optional<Match> lockById(@Param("id") String id);
}
