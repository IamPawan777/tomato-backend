package com.tomato.tomato_backend.security;

import java.io.IOException;

import org.springframework.stereotype.Component;

import com.tomato.tomato_backend.exception.ErrorResponse;

import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

/** Writes 401/403 from the security filters in the same error format as everything else. */
@Component
public class SecurityErrorWriter {

    private final JsonMapper jsonMapper;

    public SecurityErrorWriter(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public void write(HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.getWriter().write(jsonMapper.writeValueAsString(ErrorResponse.of(code, message)));
    }
}
