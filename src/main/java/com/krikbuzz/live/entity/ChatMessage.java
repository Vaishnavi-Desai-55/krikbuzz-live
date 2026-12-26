package com.krikbuzz.live.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "chat_messages", indexes = @Index(name = "ix_chat_match", columnList = "match_id,id"))
public class ChatMessage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id")
    private User user;
    @Column(name = "match_id", nullable = false, length = 40)
    private String matchId;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "match_id", insertable = false, updatable = false)
    private Match match;
    @Column(nullable = false, length = 60)
    private String username;
    @Column(nullable = false, length = 300)
    private String text;
    private Instant createdAt;

    protected ChatMessage() {}

    public ChatMessage(User user, String matchId, String text) {
        this.user = user;
        this.matchId = matchId;
        this.username = user.getName();
        this.text = text;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getText() { return text; }
    public Instant getCreatedAt() { return createdAt; }
}
