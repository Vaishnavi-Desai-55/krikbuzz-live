package com.krikbuzz.live.controller;

import com.krikbuzz.live.dto.FanDtos.*;
import com.krikbuzz.live.dto.MatchDtos.*;
import com.krikbuzz.live.security.AuthUser;
import com.krikbuzz.live.service.*;
import com.krikbuzz.live.simulator.BallSimulator;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches")
public class MatchController {
    private final MatchService matches;
    private final PredictionService predictions;
    private final ChatService chat;
    private final AskService ask;
    private final CommentaryService commentary;
    private final BallSimulator simulator;

    public MatchController(MatchService matches, PredictionService predictions, ChatService chat,
                           AskService ask, CommentaryService commentary, BallSimulator simulator) {
        this.matches = matches;
        this.predictions = predictions;
        this.chat = chat;
        this.ask = ask;
        this.commentary = commentary;
        this.simulator = simulator;
    }

    @GetMapping
    MatchesResponse list() {
        return new MatchesResponse(matches.all());
    }

    @GetMapping("/{id}")
    MatchDto one(@PathVariable String id) {
        return MatchDto.of(matches.require(id));
    }

    @GetMapping("/{id}/balls")
    BallsResponse balls(@PathVariable String id, @RequestParam(defaultValue = "0") long since) {
        matches.require(id);
        return new BallsResponse(matches.ballsSince(id, since, 0));
    }

    @PostMapping("/{id}/predictions")
    @ResponseStatus(HttpStatus.CREATED)
    PredictionDto predict(@PathVariable String id, @AuthenticationPrincipal AuthUser user,
                          @Valid @RequestBody PredictionRequest r) {
        return predictions.predict(id, user.id(), r);
    }

    @GetMapping("/{id}/leaderboard")
    LeaderboardResponse leaderboard(@PathVariable String id) {
        return predictions.leaderboard(id);
    }

    @GetMapping("/{id}/chat")
    List<ChatDto> history(@PathVariable String id) {
        return chat.recent(id);
    }

    @PostMapping("/{id}/chat")
    @ResponseStatus(HttpStatus.CREATED)
    ChatDto send(@PathVariable String id, @AuthenticationPrincipal AuthUser user,
                 @Valid @RequestBody ChatRequest r) {
        return chat.send(id, user.id(), r.text());
    }

    @PostMapping("/{id}/ask")
    AskResponse ask(@PathVariable String id, @AuthenticationPrincipal AuthUser user,
                    @Valid @RequestBody AskRequest r) {
        return new AskResponse(ask.ask(id, user.id(), r.question()));
    }

    @GetMapping("/{id}/summaries")
    List<String> summaries(@PathVariable String id) {
        return commentary.summaries(id);
    }

    @PostMapping("/{id}/simulate")
    BallDto simulate(@PathVariable String id) {
        return simulator.bowl(id);
    }
}
