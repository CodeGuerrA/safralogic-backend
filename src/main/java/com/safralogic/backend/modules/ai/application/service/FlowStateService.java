package com.safralogic.backend.modules.ai.application.service;

import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.safralogic.backend.modules.ai.application.port.FlowCloser;
import com.safralogic.backend.modules.ai.application.worker.enums.FlowState;

@Service
public class FlowStateService implements FlowCloser {

    private final Cache<String, FlowState> flowCache = Caffeine.newBuilder()
            .expireAfterWrite(30, TimeUnit.MINUTES)
            .maximumSize(1000)
            .build();

    public FlowState getFlow(String userId) {
        FlowState state = flowCache.getIfPresent(userId);
        return state != null ? state : FlowState.NONE;
    }

    public void setFlow(String userId, FlowState state) {
        if (state == FlowState.NONE) {
            flowCache.invalidate(userId);
        } else {
            flowCache.put(userId, state);
        }
    }

    @Override
    public void clearFlow(String userId) {
        flowCache.invalidate(userId);
    }
}
