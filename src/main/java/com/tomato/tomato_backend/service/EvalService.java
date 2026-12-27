package com.tomato.tomato_backend.service;

import com.tomato.tomato_backend.dto.EvalActorsRequest;
import com.tomato.tomato_backend.dto.EvalActorsResponse;

public interface EvalService {

    EvalActorsResponse createActors(EvalActorsRequest request);
}
