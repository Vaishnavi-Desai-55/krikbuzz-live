package com.krikbuzz.live.exception;

public record ApiError(int status, String message) {}
