package com.krikbuzz.live.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "predictions",
        uniqueConstraints = @UniqueConstraint(name = "uk_prediction",
                columnNames = {"user_id", "match_id", "cycle", "innings", "over_no"}),
        indexes = @Index(name = "ix_prediction_over", columnList = "match_id,cycle,innings,over_no"))
public class Prediction {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id")
    private User user;
    @Column(name = "match_id", nullable = false, length = 40)
    private String matchId;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "match_id", insertable = false, updatable = false)
    private Match match;
    private int cycle;
    private int innings;
    @Column(name = "over_no")
    private int overNo;
    @Column(nullable = false, length = 5)
    private String bucket;
    private Integer points;     // null until the over is scored

    protected Prediction() {}

    public Prediction(User user, String matchId, int cycle, int innings, int overNo, String bucket) {
        this.user = user;
        this.matchId = matchId;
        this.cycle = cycle;
        this.innings = innings;
        this.overNo = overNo;
        this.bucket = bucket;
    }

    public void score(int points) { this.points = points; }
    public Long getId() { return id; }
    public int getInnings() { return innings; }
    public int getOverNo() { return overNo; }
    public String getBucket() { return bucket; }
}
