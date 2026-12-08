package com.yks.shop.agent;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AgentMemory {

    private final Map<Long, AgentSession> sessions = new ConcurrentHashMap<>();

    public AgentSession session(Long userId) {
        return sessions.computeIfAbsent(userId, id -> new AgentSession());
    }
}
