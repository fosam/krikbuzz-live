package com.krikbuzz.backend.service;

import com.krikbuzz.backend.model.BallEvent;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.Prediction;
import com.krikbuzz.backend.repository.BallEventRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.repository.PredictionRepository;
import com.krikbuzz.backend.ws.MatchWebSocketHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class BallSimulatorService {
    private static final String[] BATTERS = {"V. Kohli", "R. Sharma", "S. Gill", "S. Yadav", "H. Pandya"};
    private static final String[] BOWLERS = {"M. Starc", "P. Cummins", "J. Hazlewood", "A. Zampa"};
    private final Random random = new Random();

    private final MatchRepository matchRepo;
    private final BallEventRepository ballRepo;
    private final PredictionRepository predictionRepo;
    private final AiService aiService;
    private final MatchWebSocketHandler wsHandler;
    private final boolean enabled;

    public BallSimulatorService(MatchRepository matchRepo, BallEventRepository ballRepo,
                                PredictionRepository predictionRepo, AiService aiService,
                                MatchWebSocketHandler wsHandler,
                                @Value("${app.simulator.enabled:true}") boolean enabled) {
        this.matchRepo = matchRepo; this.ballRepo = ballRepo; this.predictionRepo = predictionRepo;
        this.aiService = aiService; this.wsHandler = wsHandler; this.enabled = enabled;
    }

    @Scheduled(fixedRate = 3000)
    public void tickDemoMatch() {
        if (!enabled) return;
        try { simulateBall("demo"); } catch (Exception ignored) {}
    }

    @Transactional
    public BallEvent simulateBall(String matchId) {
        Match match = matchRepo.findById(matchId).orElseThrow();
        if (match.getLegalBalls() >= 120 || match.getWickets() >= 10) {
            ballRepo.deleteByMatchId(matchId);
            match.setTotalRuns(0); match.setWickets(0); match.setLegalBalls(0);
            match.setCurrentInnings(match.getCurrentInnings() == 1 ? 2 : 1);
        }
        int nextSeq = match.getLastSeq() + 1;
        int overNumber = match.getLegalBalls() / 6;
        int ballInOver = (match.getLegalBalls() % 6) + 1;

        int roll = random.nextInt(100);
        int runs = 0, extras = 0;
        String extraType = null, wicketType = null;
        boolean isLegal = true, isWicket = false;

        if (roll < 6) { isWicket = true; wicketType = random.nextBoolean() ? "caught" : "bowled"; }
        else if (roll < 12) { extras = 1; extraType = "WD"; isLegal = false; }
        else if (roll < 30) runs = 0;
        else if (roll < 62) runs = 1;
        else if (roll < 74) runs = 2;
        else if (roll < 90) runs = 4;
        else runs = 6;

        BallEvent b = new BallEvent();
        b.setMatchId(matchId); b.setSeq(nextSeq); b.setInnings(match.getCurrentInnings());
        b.setOverNumber(overNumber); b.setBallInOver(ballInOver);
        b.setBatter(BATTERS[(match.getWickets() + random.nextInt(2)) % BATTERS.length]);
        b.setBowler(BOWLERS[overNumber % BOWLERS.length]);
        b.setRuns(runs); b.setExtras(extras); b.setExtraType(extraType);
        b.setLegal(isLegal); b.setWicket(isWicket); b.setWicketType(wicketType);
        b.setCommentary(aiService.buildGroundedCommentary(b));
        ballRepo.save(b);

        match.setTotalRuns(match.getTotalRuns() + runs + extras);
        if (isWicket) match.setWickets(match.getWickets() + 1);
        if (isLegal) match.setLegalBalls(match.getLegalBalls() + 1);
        match.setLastSeq(nextSeq); match.setUpdatedAt(Instant.now());
        matchRepo.save(match);

        if (isLegal && match.getLegalBalls() % 6 == 0) {
            scoreOverPredictions(matchId, match.getCurrentInnings(), overNumber);
        }

        Map<String, Object> scoreSnapshot = Map.of(
                "runs", match.getTotalRuns(), "wickets", match.getWickets(),
                "overs", match.getOversDisplay(), "runRate", match.getRunRate(), "innings", match.getCurrentInnings());
        wsHandler.broadcastBall(b, scoreSnapshot);
        aiService.enrichCommentaryAsync(b);
        return b;
    }

    private void scoreOverPredictions(String matchId, int innings, int overNumber) {
        List<Prediction> pending = predictionRepo.findByMatchIdAndInningsAndOverNumberAndScoredFalse(matchId, innings, overNumber);
        if (pending.isEmpty()) return;
        int overRuns = ballRepo.findByMatchIdAndInningsAndOverNumber(matchId, innings, overNumber)
                .stream().mapToInt(b -> b.getRuns() + b.getExtras()).sum();
        String actualBucket = overRuns <= 5 ? "0-5" : (overRuns <= 10 ? "6-10" : "11+");
        List<String> order = List.of("0-5", "6-10", "11+");
        int actualIdx = order.indexOf(actualBucket);
        for (Prediction p : pending) {
            int predIdx = order.indexOf(p.getBucket());
            p.setPointsAwarded(predIdx == actualIdx ? 10 : (Math.abs(predIdx - actualIdx) == 1 ? 3 : 0));
            p.setScored(true);
            predictionRepo.save(p);
        }
    }
}
