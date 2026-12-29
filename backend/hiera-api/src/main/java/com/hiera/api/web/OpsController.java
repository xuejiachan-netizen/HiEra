package com.hiera.api.web;

import com.hiera.ledger.Ledger;
import com.hiera.ledger.LedgerEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Read-side endpoints for the immutable audit ledger. */
@RestController
@RequestMapping("/v1")
public class OpsController {

    private final Ledger ledger;

    public OpsController(Ledger ledger) {
        this.ledger = ledger;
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
