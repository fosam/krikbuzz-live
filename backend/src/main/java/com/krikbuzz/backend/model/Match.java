package com.krikbuzz.backend.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "matches")
public class Match {
    @Id
    private String id;
    private String title;
    @Column(name = "team_a") private String teamA;
    @Column(name = "team_b") private String teamB;
    private String status = "LIVE";
    @Column(name = "current_innings") private int currentInnings = 1;
    @Column(name = "total_runs") private int totalRuns = 0;
    private int wickets = 0;
    @Column(name = "legal_balls") private int legalBalls = 0;
    @Column(name = "last_seq") private int lastSeq = 0;
    @Column(name = "updated_at") private Instant updatedAt = Instant.now();

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getTeamA() { return teamA; }
    public void setTeamA(String teamA) { this.teamA = teamA; }
    public String getTeamB() { return teamB; }
    public void setTeamB(String teamB) { this.teamB = teamB; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getCurrentInnings() { return currentInnings; }
    public void setCurrentInnings(int currentInnings) { this.currentInnings = currentInnings; }
    public int getTotalRuns() { return totalRuns; }
    public void setTotalRuns(int totalRuns) { this.totalRuns = totalRuns; }
    public int getWickets() { return wickets; }
    public void setWickets(int wickets) { this.wickets = wickets; }
    public int getLegalBalls() { return legalBalls; }
    public void setLegalBalls(int legalBalls) { this.legalBalls = legalBalls; }
    public int getLastSeq() { return lastSeq; }
    public void setLastSeq(int lastSeq) { this.lastSeq = lastSeq; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public String getOversDisplay() { return (legalBalls / 6) + "." + (legalBalls % 6); }
    public double getRunRate() {
        if (legalBalls == 0) return 0.0;
        return Math.round((totalRuns * 6.0 / legalBalls) * 100.0) / 100.0;
    }
}
