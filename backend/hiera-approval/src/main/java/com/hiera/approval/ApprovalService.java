package com.hiera.approval;

import java.util.List;
import java.util.Optional;

/** Approval queue contract. Implementations must be thread-safe and durable in production. */
public interface ApprovalService {

    ApprovalTask request(ApprovalTask task);

    Optional<ApprovalTask> get(String id);

    ApprovalTask approve(String id, String by, String comment);

    ApprovalTask reject(String id, String by, String comment);

    List<ApprovalTask> pending();

    /** Expires overdue tasks; returns those that transitioned. */
    List<ApprovalTask> expireOverdue();
}
