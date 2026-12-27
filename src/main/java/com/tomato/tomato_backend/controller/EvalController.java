package com.tomato.tomato_backend.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tomato.tomato_backend.dto.EvalActorsRequest;
import com.tomato.tomato_backend.dto.EvalActorsResponse;
import com.tomato.tomato_backend.service.EvalService;

import jakarta.validation.Valid;

/** Test hooks for the automated evaluation. Off unless EVAL_ENABLED=true. */
@RestController
@RequestMapping("/api/eval")
@ConditionalOnProperty(name = "app.eval.enabled", havingValue = "true")
public class EvalController {

    private final EvalService evalService;

    public EvalController(EvalService evalService) {
        this.evalService = evalService;
    }

    @PostMapping("/actors")
    public EvalActorsResponse createActors(@Valid @RequestBody EvalActorsRequest request) {
        return evalService.createActors(request);
    }
}
