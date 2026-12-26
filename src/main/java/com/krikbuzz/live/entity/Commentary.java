package com.krikbuzz.live.entity;

import jakarta.persistence.*;

/** One line per ball (kind BALL), or an innings summary (kind SUMMARY). */
@Entity
@Table(name = "commentary",
        uniqueConstraints = @UniqueConstraint(name = "uk_commentary", columnNames = {"match_id", "ball_seq", "kind"}))
public class Commentary {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "match_id", nullable = false, length = 40)
    private String matchId;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "match_id", insertable = false, updatable = false)
    private Match match;
    @Column(name = "ball_seq")
    private long ballSeq;
    @Column(length = 10)
    private String kind;
    @Column(length = 1000)
    private String text;
    @Column(length = 10)
    private String source;      // AI or TEMPLATE

    protected Commentary() {}

    public Commentary(String matchId, long ballSeq, String kind, String text, String source) {
        this.matchId = matchId;
        this.ballSeq = ballSeq;
        this.kind = kind;
        this.text = text;
        this.source = source;
    }

    public long getBallSeq() { return ballSeq; }
    public String getText() { return text; }
    public String getSource() { return source; }
}
