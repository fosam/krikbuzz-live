package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.model.BallEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface BallEventRepository extends JpaRepository<BallEvent, Long> {
    List<BallEvent> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(String matchId, int since);
    List<BallEvent> findByMatchIdOrderBySeqAsc(String matchId);
    List<BallEvent> findByMatchIdAndInningsAndOverNumber(String matchId, int innings, int overNumber);
    void deleteByMatchId(String matchId);
}
