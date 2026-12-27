package com.tomato.tomato_backend.exception;

import java.util.List;

/** The single error format of the whole API: {"error": {"code", "message", "details"}} */
public record ErrorResponse(Body error) {

    public record Body(String code, String message, List<String> details) {
    }

    public static ErrorResponse of(String code, String message) {
        return new ErrorResponse(new Body(code, message, List.of()));
    }

    public static ErrorResponse of(String code, String message, List<String> details) {
        return new ErrorResponse(new Body(code, message, details));
    }
}
