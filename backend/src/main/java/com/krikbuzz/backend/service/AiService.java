package com.krikbuzz.backend.service;

import com.krikbuzz.backend.model.BallEvent;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.repository.BallEventRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;

@Service
public class AiService {
    private static final List<String> BANNED = List.of("idiot", "stupid", "hate", "abuse", "trash", "scam", "kill");
    private final BallEventRepository ballRepo;
    private final String geminiApiKey;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    public AiService(BallEventRepository ballRepo, @Value("${app.ai.gemini-api-key:}") String geminiApiKey) {
        this.ballRepo = ballRepo;
        this.geminiApiKey = geminiApiKey;
    }

    public String buildGroundedCommentary(BallEvent b) {
        if (b.isWicket()) return String.format("OUT! %s removes %s (%s) on %d.%d.", b.getBowler(), b.getBatter(),
                b.getWicketType() == null ? "wicket" : b.getWicketType(), b.getOverNumber(), b.getBallInOver());
        if ("WD".equals(b.getExtraType())) return String.format("Wide by %s to %s (+1).", b.getBowler(), b.getBatter());
        if (b.getRuns() == 6) return String.format("SIX! %s launches %s.", b.getBatter(), b.getBowler());
        if (b.getRuns() == 4) return String.format("FOUR! %s guides %s to the rope.", b.getBatter(), b.getBowler());
        if (b.getRuns() == 0) return String.format("Dot ball from %s to %s.", b.getBowler(), b.getBatter());
        return String.format("%s takes %d off %s.", b.getBatter(), b.getRuns(), b.getBowler());
    }

    @Async
    public void enrichCommentaryAsync(BallEvent b) {
        if (geminiApiKey == null || geminiApiKey.isBlank()) return;
        try {
            String prompt = String.format("Write one crisp 1-line cricket commentary using ONLY: batter=%s, bowler=%s, runs=%d, wicket=%s",
                    b.getBatter(), b.getBowler(), b.getRuns(), b.isWicket());
            String body = "{\"contents\":[{\"parts\":[{\"text\":\"" + prompt.replace("\"", "") + "\"}]}]}";
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=" + geminiApiKey))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(4))
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 200 && b.getId() != null) {
                ballRepo.findById(b.getId()).ifPresent(saved -> {
                    if (saved.getCommentary() == null || saved.getCommentary().isBlank()) {
                        saved.setCommentary(buildGroundedCommentary(b));
                        ballRepo.save(saved);
                    }
                });
            }
        } catch (Exception ignored) {}
    }

    public boolean isAbusive(String text) {
        if (text == null) return false;
        String lower = text.toLowerCase(Locale.ROOT);
        return BANNED.stream().anyMatch(lower::contains);
    }

    public String answerQuestion(Match match, String question) {
        String q = question == null ? "" : question.toLowerCase(Locale.ROOT).trim();
        List<BallEvent> balls = ballRepo.findByMatchIdOrderBySeqAsc(match.getId());
        if (balls.isEmpty()) return "No deliveries have been recorded yet for this match.";

        Map<String, Integer> batterRuns = new HashMap<>();
        Map<String, Integer> bowlerWickets = new HashMap<>();
        for (BallEvent b : balls) {
            batterRuns.merge(b.getBatter(), b.getRuns(), Integer::sum);
            if (b.isWicket()) bowlerWickets.merge(b.getBowler(), 1, Integer::sum);
        }
        if (q.contains("top scorer") || q.contains("most runs")) {
            var best = batterRuns.entrySet().stream().max(Map.Entry.comparingByValue()).orElse(null);
            return best == null ? "No batter stats yet." : String.format("Top scorer is %s with %d runs.", best.getKey(), best.getValue());
        }
        if (q.contains("wicket") || q.contains("bowler")) {
            var best = bowlerWickets.entrySet().stream().max(Map.Entry.comparingByValue()).orElse(null);
            return best == null ? "No wickets recorded yet." : String.format("Top wicket-taker is %s with %d wicket(s). Total wickets: %d.", best.getKey(), best.getValue(), match.getWickets());
        }
        if (q.contains("score") || q.contains("run rate") || q.contains("over")) {
            return String.format("%s is %d/%d in %s overs (CRR %.2f).", match.getTitle(), match.getTotalRuns(), match.getWickets(), match.getOversDisplay(), match.getRunRate());
        }
        return "I can only answer questions grounded in stored match data (score, overs, run rate, top scorer, wickets).";
    }

    public Map<String, Object> buildInningsSummary(Match match) {
        List<BallEvent> balls = ballRepo.findByMatchIdOrderBySeqAsc(match.getId());
        int boundaries = (int) balls.stream().filter(b -> b.getRuns() == 4 || b.getRuns() == 6).count();
        int wickets = (int) balls.stream().filter(BallEvent::isWicket).count();
        List<String> highlights = List.of(
                String.format("Score reached %d/%d in %s overs.", match.getTotalRuns(), match.getWickets(), match.getOversDisplay()),
                String.format("Boundaries struck: %d across %d recorded deliveries.", boundaries, balls.size()),
                String.format("Wickets recorded in feed: %d.", wickets)
        );
        return Map.of("matchId", match.getId(), "innings", match.getCurrentInnings(), "highlights", highlights);
    }
}
