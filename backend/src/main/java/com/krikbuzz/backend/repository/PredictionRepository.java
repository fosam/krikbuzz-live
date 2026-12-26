package com.krikbuzz.backend.repository;

import com.krikbuzz.backend.model.Prediction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface PredictionRepository extends JpaRepository<Prediction, Long> {
    boolean existsByMatchIdAndUserIdAndInningsAndOverNumber(String matchId, Long userId, int innings, int overNumber);
    List<Prediction> findByMatchIdAndInningsAndOverNumberAndScoredFalse(String matchId, int innings, int overNumber);

    @Query("SELECT p.userId, u.name, COALESCE(SUM(p.pointsAwarded), 0) AS total " +
           "FROM Prediction p JOIN User u ON u.id = p.userId " +
           "WHERE p.matchId = :matchId " +
           "GROUP BY p.userId, u.name " +
           "ORDER BY total DESC")
    List<Object[]> findLeaderboard(@Param("matchId") String matchId);
}
