package com.safralogic.backend.modules.ai.application.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.ai.application.worker.FlowState;

@Service
public class FlowStateService {

    private static final Duration TTL = Duration.ofMinutes(30);

    private final Map<String, Instant> activeFlows = new ConcurrentHashMap<>();

    public FlowState getFlow(String userId) {
        Instant expiry = activeFlows.get(userId);
        if (expiry == null || Instant.now().isAfter(expiry)) {
            activeFlows.remove(userId);
            return FlowState.NONE;
        }
        return FlowState.REGISTRATION_ACTIVE;
    }

    public void setFlow(String userId, FlowState state) {
        if (state == FlowState.NONE) {
            activeFlows.remove(userId);
        } else {
            activeFlows.put(userId, Instant.now().plus(TTL));
        }
    }

    public void clearFlow(String userId) {
        activeFlows.remove(userId);
    }
}
