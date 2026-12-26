package com.krikbuzz.live.dto;

import com.krikbuzz.live.entity.ChatMessage;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public final class FanDtos {
    private FanDtos() {}

    public record PredictionRequest(@NotNull @Min(1) @Max(2) Integer innings,
                                    @NotNull @Min(1) Integer over,
                                    @NotNull @Pattern(regexp = "0-5|6-10|11\\+") String bucket) {}

    public record PredictionDto(Long id, String matchId, int innings, int over, String bucket) {}

    public record LeaderboardEntry(int rank, Long userId, String name, long points) {}

    public record LeaderboardResponse(List<LeaderboardEntry> leaderboard) {}

    public record ChatRequest(@NotBlank @Size(max = 300) String text) {}

    public record ChatDto(String type, Long id, String matchId, String username, String text, Instant timestamp) {
        public static ChatDto of(ChatMessage m, String matchId) {
            return new ChatDto("chat", m.getId(), matchId, m.getUsername(), m.getText(), m.getCreatedAt());
        }
    }

    public record AskRequest(@NotBlank @Size(max = 300) String question) {}

    public record AskResponse(String answer) {}
}
