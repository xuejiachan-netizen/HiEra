package com.hiera.approval;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** In-memory approval queue. Production persists tasks via JdbcApprovalService. */
public class InMemoryApprovalService implements ApprovalService {

    private final ConcurrentMap<String, ApprovalTask> tasks = new ConcurrentHashMap<>();
    private final Clock clock;

    public InMemoryApprovalService(Clock clock) {
        this.clock = clock;
    }

    @Override
    public ApprovalTask request(ApprovalTask task) {
        tasks.put(task.id(), task);
        return task;
    }

    @Override
    public Optional<ApprovalTask> get(String id) {
        return Optional.ofNullable(tasks.get(id));
    }

    @Override
    public ApprovalTask approve(String id, String by, String comment) {
        return decide(id, ApprovalTask.Status.APPROVED, by, comment);
    }

    @Override
    public ApprovalTask reject(String id, String by, String comment) {
        return decide(id, ApprovalTask.Status.REJECTED, by, comment);
    }

    @Override
    public List<ApprovalTask> pending() {
        return tasks.values().stream().filter(ApprovalTask::isPending).toList();
    }

    /** Expires overdue tasks; returns those that transitioned. */
    @Override
    public List<ApprovalTask> expireOverdue() {
        return tasks.entrySet().stream()
                .map(Map.Entry::getValue)
                .filter(task -> task.isExpiredAt(clock.instant()))
                .map(task -> {
                    ApprovalTask expired = task.expire(clock.instant());
                    tasks.put(expired.id(), expired);
                    return expired;
                })
                .toList();
    }

    private ApprovalTask decide(String id, ApprovalTask.Status decision, String by, String comment) {
        ApprovalTask current = tasks.get(id);
        if (current == null) {
            throw new IllegalArgumentException("Unknown approval task: " + id);
        }
        ApprovalTask decided = current.decide(decision, by, comment, clock.instant());
        tasks.put(id, decided);
        return decided;
    }
}
