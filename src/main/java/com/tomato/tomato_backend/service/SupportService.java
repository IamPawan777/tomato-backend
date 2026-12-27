package com.tomato.tomato_backend.service;

import com.tomato.tomato_backend.dto.DelayReportResponse;
import com.tomato.tomato_backend.dto.SupportRequest;
import com.tomato.tomato_backend.dto.SupportResponse;
import com.tomato.tomato_backend.security.CurrentUser;

public interface SupportService {

    SupportResponse ask(SupportRequest request, CurrentUser user);

    /** For ops: every active order that is late, grouped by reason. */
    DelayReportResponse delayReport();
}
