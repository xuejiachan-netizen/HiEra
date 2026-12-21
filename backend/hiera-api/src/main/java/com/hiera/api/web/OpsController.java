package com.hiera.api.web;

import com.hiera.approval.ApprovalService;
import com.hiera.approval.ApprovalTask;
import com.hiera.ledger.Ledger;
import com.hiera.ledger.LedgerEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Read-side endpoints for approvals and the audit ledger. */
@RestController
@RequestMapping("/v1")
public class OpsController {

    private final ApprovalService approvals;
    private final Ledger ledger;

    public OpsController(ApprovalService approvals, Ledger ledger) {
        this.approvals = approvals;
        this.ledger = ledger;
    }

    @GetMapping("/approvals/pending")
    public List<ApprovalTask> pendingApprovals() {
        return approvals.pending();
    }

    @GetMapping("/ledger/{paymentId}")
    public List<LedgerEvent> ledgerFor(@PathVariable String paymentId) {
        return ledger.eventsFor(paymentId);
    }

    @GetMapping("/ledger/health")
    public LedgerHealth ledgerHealth() {
        return new LedgerHealth(ledger.verifyChain());
    }

    public record LedgerHealth(boolean chainIntact) {
    }
}
