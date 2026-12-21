package com.hiera.agent;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Manages agent sessions. Backed by in-memory state here; production persists sessions so
 * they survive restarts (requirement FR-03).
 */
public class SessionManager {

    public record Session(String id, String agentId, String tenantId, Instant createdAt, String state) {
        Session withState(String newState) {
            return new Session(id, agentId, tenantId, createdAt, newState);
        }
    }

    private final ConcurrentMap<String, Session> sessions = new ConcurrentHashMap<>();

    public Session open(String agentId, String tenantId) {
        Session session = new Session(UUID.randomUUID().toString(), agentId, tenantId, Instant.now(), "OPEN");
        sessions.put(session.id(), session);
        return session;
    }

    public Session transition(String sessionId, String state) {
        return sessions.compute(sessionId, (id, existing) -> {
            if (existing == null) {
                throw new IllegalArgumentException("Unknown session: " + id);
            }
            return existing.withState(state);
        });
    }

    public Session get(String sessionId) {
        Session session = sessions.get(sessionId);
        if (session == null) {
            throw new IllegalArgumentException("Unknown session: " + sessionId);
        }
        return session;
    }
}
