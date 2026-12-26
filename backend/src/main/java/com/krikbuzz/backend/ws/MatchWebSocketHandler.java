package com.krikbuzz.backend.ws;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.backend.model.BallEvent;
import com.krikbuzz.backend.repository.BallEventRepository;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.net.URI;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

@Component
public class MatchWebSocketHandler extends TextWebSocketHandler {
    private final BallEventRepository ballRepo;
    private final ObjectMapper mapper = new ObjectMapper();
    private final Map<String, Set<WebSocketSession>> matchSessions = new ConcurrentHashMap<>();

    public MatchWebSocketHandler(BallEventRepository ballRepo) { this.ballRepo = ballRepo; }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        URI uri = session.getUri();
        String matchId = "demo";
        int since = 0;
        if (uri != null) {
            var params = UriComponentsBuilder.fromUri(uri).build().getQueryParams();
            if (params.containsKey("matchId")) matchId = params.getFirst("matchId");
            if (params.containsKey("since")) {
                try { since = Integer.parseInt(params.getFirst("since")); } catch (NumberFormatException ignored) {}
            }
        }
        session.getAttributes().put("matchId", matchId);
        matchSessions.computeIfAbsent(matchId, k -> new CopyOnWriteArraySet<>()).add(session);

        for (BallEvent b : ballRepo.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(matchId, since)) {
            sendSafe(session, toPayload(b));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String matchId = (String) session.getAttributes().getOrDefault("matchId", "demo");
        Set<WebSocketSession> s = matchSessions.get(matchId);
        if (s != null) s.remove(session);
    }

    public void broadcastBall(BallEvent ball, Map<String, Object> scoreSnapshot) {
        Map<String, Object> payload = toPayload(ball);
        payload.put("score", scoreSnapshot);
        broadcast(ball.getMatchId(), payload);
    }

    public void broadcast(String matchId, Map<String, Object> payload) {
        Set<WebSocketSession> s = matchSessions.get(matchId);
        if (s == null || s.isEmpty()) return;
        for (WebSocketSession session : s) sendSafe(session, payload);
    }

    private Map<String, Object> toPayload(BallEvent b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", "ball"); m.put("seq", b.getSeq()); m.put("matchId", b.getMatchId());
        m.put("innings", b.getInnings()); m.put("over", b.getOverNumber()); m.put("ballInOver", b.getBallInOver());
        m.put("batter", b.getBatter()); m.put("bowler", b.getBowler()); m.put("runs", b.getRuns());
        m.put("extras", b.getExtras()); m.put("extraType", b.getExtraType()); m.put("isLegal", b.isLegal());
        m.put("isWicket", b.isWicket()); m.put("wicketType", b.getWicketType()); m.put("commentary", b.getCommentary());
        return m;
    }

    private synchronized void sendSafe(WebSocketSession session, Map<String, Object> payload) {
        if (!session.isOpen()) return;
        try { session.sendMessage(new TextMessage(mapper.writeValueAsString(payload))); } catch (IOException ignored) {}
    }
}
