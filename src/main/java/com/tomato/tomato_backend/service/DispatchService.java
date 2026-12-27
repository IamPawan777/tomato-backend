package com.tomato.tomato_backend.service;

public interface DispatchService {

    /** Offers a READY order to the next nearest free rider, if it has no open offer. */
    void dispatch(Long orderId);
}
