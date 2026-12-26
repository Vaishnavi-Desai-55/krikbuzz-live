package com.krikbuzz.live.service;

import com.krikbuzz.live.dto.FanDtos.ChatDto;
import com.krikbuzz.live.entity.ChatMessage;
import com.krikbuzz.live.exception.ApiException;
import com.krikbuzz.live.repository.ChatMessageRepository;
import com.krikbuzz.live.repository.UserRepository;
import com.krikbuzz.live.websocket.EventPublisher;
import java.time.Duration;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ChatService {
    private final ChatMessageRepository chat;
    private final UserRepository users;
    private final MatchService matches;
    private final RateLimiter limiter;
    private final ModerationService moderation;
    private final EventPublisher publisher;

    public ChatService(ChatMessageRepository chat, UserRepository users, MatchService matches,
                       RateLimiter limiter, ModerationService moderation, EventPublisher publisher) {
        this.chat = chat;
        this.users = users;
        this.matches = matches;
        this.limiter = limiter;
        this.moderation = moderation;
        this.publisher = publisher;
    }

    public ChatDto send(String matchId, Long userId, String text) {
        matches.require(matchId);
        limiter.check("chat:" + userId, 5, Duration.ofSeconds(10));
        moderation.check(text);
        var user = users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User no longer exists"));
        ChatDto dto = ChatDto.of(chat.save(new ChatMessage(user, matchId, text.trim())), matchId);
        publisher.publish(matchId, "chat", null, dto);
        return dto;
    }

    public List<ChatDto> recent(String matchId) {
        return chat.findTop50ByMatchIdOrderByIdDesc(matchId).reversed().stream()
                .map(m -> ChatDto.of(m, matchId)).toList();
    }
}
