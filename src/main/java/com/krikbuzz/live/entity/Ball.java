package com.krikbuzz.live.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "balls",
        uniqueConstraints = @UniqueConstraint(name = "uk_ball_match_seq", columnNames = {"match_id", "seq"}),
        indexes = @Index(name = "ix_ball_over", columnList = "match_id,cycle,innings,over_no"))
public class Ball {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "match_id", nullable = false, length = 40)
    private String matchId;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "match_id", insertable = false, updatable = false)
    private Match match;
    private long seq;
    private int cycle;
    private int innings;
    @Column(name = "over_no")
    private int overNo;
    private int ballNo;
    @Enumerated(EnumType.STRING) @Column(length = 10)
    private DeliveryType deliveryType;
    private int runsBatter;
    private int extraRuns;
    private boolean wicket;
    private String batter;
    private String bowler;
    private int scoreRuns;      // scoreboard snapshot after this delivery
    private int scoreWickets;
    private int legalBalls;
    private int target;
    private Instant createdAt;

    protected Ball() {}

    /** Call before the match state is updated; then call snapshot(). */
    public Ball(Match m, long seq, DeliveryType type, int runsBatter, int extraRuns,
                boolean wicket, String batter, String bowler) {
        this.matchId = m.getId();
        this.seq = seq;
        this.cycle = m.getCycle();
        this.innings = m.getInnings();
        this.overNo = m.getOverNo();
        this.ballNo = m.getLegalInOver() + 1;
        this.deliveryType = type;
        this.runsBatter = runsBatter;
        this.extraRuns = extraRuns;
        this.wicket = wicket;
        this.batter = batter;
        this.bowler = bowler;
        this.createdAt = Instant.now();
    }

    public void snapshot(Match m) {
        scoreRuns = m.getRuns();
        scoreWickets = m.getWickets();
        legalBalls = m.getLegalBalls();
        target = m.getTarget();
    }

    public int total() { return runsBatter + extraRuns; }
    public String getMatchId() { return matchId; }
    public long getSeq() { return seq; }
    public int getCycle() { return cycle; }
    public int getInnings() { return innings; }
    public int getOverNo() { return overNo; }
    public int getBallNo() { return ballNo; }
    public DeliveryType getDeliveryType() { return deliveryType; }
    public int getRunsBatter() { return runsBatter; }
    public int getExtraRuns() { return extraRuns; }
    public boolean isWicket() { return wicket; }
    public String getBatter() { return batter; }
    public String getBowler() { return bowler; }
    public int getScoreRuns() { return scoreRuns; }
    public int getScoreWickets() { return scoreWickets; }
    public int getLegalBalls() { return legalBalls; }
    public int getTarget() { return target; }
    public Instant getCreatedAt() { return createdAt; }
}
