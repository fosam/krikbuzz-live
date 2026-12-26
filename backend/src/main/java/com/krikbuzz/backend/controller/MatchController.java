package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.model.*;
import com.krikbuzz.backend.repository.*;
import com.krikbuzz.backend.service.AiService;
import com.krikbuzz.backend.service.BallSimulatorService;
import com.krikbuzz.backend.ws.MatchWebSocketHandler;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api/matches")
public class MatchController {
    private static final Set<String> VALID_BUCKETS = Set.of("0-5", "6-10", "11+");
    private final Map<String, Deque<Long>> chatRateLimits = new ConcurrentHashMap<>();

    private final MatchRepository matchRepo;
    private final BallEventRepository ballRepo;
    private final PredictionRepository predictionRepo;
    private final ChatMessageRepository chatRepo;
    private final BallSimulatorService simulator;
    private final AiService aiService;
    private final MatchWebSocketHandler wsHandler;

    public MatchController(MatchRepository matchRepo, BallEventRepository ballRepo,
                           PredictionRepository predictionRepo, ChatMessageRepository chatRepo,
                           BallSimulatorService simulator, AiService aiService, MatchWebSocketHandler wsHandler) {
        this.matchRepo = matchRepo; this.ballRepo = ballRepo; this.predictionRepo = predictionRepo;
        this.chatRepo = chatRepo; this.simulator = simulator; this.aiService = aiService; this.wsHandler = wsHandler;
    }

    @GetMapping
    public List<Map<String, Object>> listMatches() {
        return matchRepo.findAll().stream().map(m -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", m.getId()); item.put("title", m.getTitle());
            item.put("teamA", m.getTeamA()); item.put("teamB", m.getTeamB());
            item.put("status", m.getStatus()); item.put("innings", m.getCurrentInnings());
            item.put("runs", m.getTotalRuns()); item.put("wickets", m.getWickets());
            item.put("overs", m.getOversDisplay()); item.put("runRate", m.getRunRate());
            item.put("lastSeq", m.getLastSeq());
            return item;
        }).toList();
    }

    @GetMapping("/{id}/balls")
    public Map<String, Object> getBalls(@PathVariable String id, @RequestParam(defaultValue = "0") int since) {
        return Map.of("balls", ballRepo.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(id, since));
    }

    @GetMapping("/{id}/summary")
    public ResponseEntity<?> summary(@PathVariable String id) {
        Match match = matchRepo.findById(id).orElse(null);
        if (match == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(aiService.buildInningsSummary(match));
    }

    @PostMapping("/{id}/simulate")
    public ResponseEntity<?> simulate(@PathVariable String id) {
        return ResponseEntity.ok(Map.of("ball", simulator.simulateBall(id)));
    }

    @PostMapping("/{id}/predictions")
    @SuppressWarnings("unchecked")
    public ResponseEntity<?> predict(@PathVariable String id, @RequestBody Map<String, Object> body, Authentication auth) {
        Match match = matchRepo.findById(id).orElse(null);
        if (match == null) return ResponseEntity.notFound().build();
        Map<String, Object> details = (Map<String, Object>) auth.getDetails();
        Long userId = (Long) details.get("userId");
        int innings = ((Number) body.getOrDefault("innings", match.getCurrentInnings())).intValue();
        int over = ((Number) body.getOrDefault("over", -1)).intValue();
        String bucket = String.valueOf(body.getOrDefault("bucket", ""));

        if (!VALID_BUCKETS.contains(bucket)) return ResponseEntity.badRequest().body(Map.of("error", "Bucket must be 0-5, 6-10, or 11+"));
        if (over <= match.getLegalBalls() / 6) return ResponseEntity.status(409).body(Map.of("error", "Predictions are locked for this over"));
        if (predictionRepo.existsByMatchIdAndUserIdAndInningsAndOverNumber(id, userId, innings, over)) {
            return ResponseEntity.status(409).body(Map.of("error", "Already predicted for this over"));
        }
        Prediction p = new Prediction();
        p.setMatchId(id); p.setUserId(userId); p.setInnings(innings); p.setOverNumber(over); p.setBucket(bucket);
        predictionRepo.save(p);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", p.getId(), "innings", innings, "over", over, "bucket", bucket));
    }

    @GetMapping("/{id}/leaderboard")
    public Map<String, Object> leaderboard(@PathVariable String id) {
        List<Map<String, Object>> board = predictionRepo.findLeaderboard(id).stream()
                .map(r -> Map.<String, Object>of("userId", r[0], "name", r[1], "points", r[2])).toList();
        return Map.of("leaderboard", board);
    }

    @GetMapping("/{id}/chat")
    public Map<String, Object> getChat(@PathVariable String id) {
        List<ChatMessage> msgs = new ArrayList<>(chatRepo.findTop50ByMatchIdOrderByCreatedAtDesc(id));
        Collections.reverse(msgs);
        return Map.of("messages", msgs);
    }

    @PostMapping("/{id}/chat")
    @SuppressWarnings("unchecked")
    public ResponseEntity<?> postChat(@PathVariable String id, @RequestBody Map<String, String> body, Authentication auth) {
        Map<String, Object> details = (Map<String, Object>) auth.getDetails();
        Long userId = (Long) details.get("userId");
        String userName = (String) details.get("name");
        String text = body.getOrDefault("text", "").trim();
        if (text.isEmpty()) return ResponseEntity.badRequest().body(Map.of("error", "Message cannot be empty"));

        String key = id + ":" + userId;
        long now = System.currentTimeMillis();
        Deque<Long> q = chatRateLimits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && now - q.peekFirst() > 10_000) q.pollFirst();
            if (q.size() >= 5) return ResponseEntity.status(429).body(Map.of("error", "Rate limit exceeded"));
            q.addLast(now);
        }
        if (aiService.isAbusive(text)) return ResponseEntity.unprocessableEntity().body(Map.of("error", "Message blocked by moderation"));

        ChatMessage msg = new ChatMessage();
        msg.setMatchId(id); msg.setUserId(userId); msg.setUserName(userName); msg.setText(text);
        chatRepo.save(msg);
        wsHandler.broadcast(id, Map.of("type", "chat", "userName", userName, "text", text, "createdAt", msg.getCreatedAt().toString()));
        return ResponseEntity.status(HttpStatus.CREATED).body(msg);
    }

    @PostMapping("/{id}/ask")
    public ResponseEntity<?> ask(@PathVariable String id, @RequestBody Map<String, String> body) {
        Match match = matchRepo.findById(id).orElse(null);
        if (match == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(Map.of("answer", aiService.answerQuestion(match, body.getOrDefault("question", ""))));
    }
}
