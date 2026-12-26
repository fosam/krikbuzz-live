package com.krikbuzz.backend.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "ball_events")
public class BallEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "match_id", nullable = false) private String matchId;
    private int seq;
    private int innings;
    @Column(name = "over_number") private int overNumber;
    @Column(name = "ball_in_over") private int ballInOver;
    private String batter;
    private String bowler;
    private int runs;
    private int extras;
    @Column(name = "extra_type") private String extraType;
    @Column(name = "is_legal") private boolean isLegal = true;
    @Column(name = "is_wicket") private boolean isWicket = false;
    @Column(name = "wicket_type") private String wicketType;
    @Column(columnDefinition = "TEXT") private String commentary;
    @Column(name = "created_at") private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public String getMatchId() { return matchId; }
    public void setMatchId(String matchId) { this.matchId = matchId; }
    public int getSeq() { return seq; }
    public void setSeq(int seq) { this.seq = seq; }
    public int getInnings() { return innings; }
    public void setInnings(int innings) { this.innings = innings; }
    public int getOverNumber() { return overNumber; }
    public void setOverNumber(int overNumber) { this.overNumber = overNumber; }
    public int getBallInOver() { return ballInOver; }
    public void setBallInOver(int ballInOver) { this.ballInOver = ballInOver; }
    public String getBatter() { return batter; }
    public void setBatter(String batter) { this.batter = batter; }
    public String getBowler() { return bowler; }
    public void setBowler(String bowler) { this.bowler = bowler; }
    public int getRuns() { return runs; }
    public void setRuns(int runs) { this.runs = runs; }
    public int getExtras() { return extras; }
    public void setExtras(int extras) { this.extras = extras; }
    public String getExtraType() { return extraType; }
    public void setExtraType(String extraType) { this.extraType = extraType; }
    public boolean isLegal() { return isLegal; }
    public void setLegal(boolean legal) { isLegal = legal; }
    public boolean isWicket() { return isWicket; }
    public void setWicket(boolean wicket) { isWicket = wicket; }
    public String getWicketType() { return wicketType; }
    public void setWicketType(String wicketType) { this.wicketType = wicketType; }
    public String getCommentary() { return commentary; }
    public void setCommentary(String commentary) { this.commentary = commentary; }
    public Instant getCreatedAt() { return createdAt; }
}
