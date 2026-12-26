package com.krikbuzz.live.websocket;

/** seq is set only for balls. */
public record LiveEvent(String matchId, String type, Long seq, String json) {}
