package com.hiera.mandate;

import com.hiera.common.model.Money;
import com.hiera.mandate.MandateSigner;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class MandateSignerTest {

    @Test
    void signatureRoundTripsAndDetectsTampering() {
        MandateSigner signer = MandateSigner.generate();
        Mandate mandate = new Mandate("m-1", "demo", "agent-1", "alice",
                Money.of("100.00", "USD"), Set.of("api.openai.com"),
                Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2027-01-01T00:00:00Z"), "nonce-1");

        String signature = signer.sign(mandate);
        assertThat(signer.verify(mandate, signature)).isTrue();

        Mandate tampered = new Mandate("m-1", "demo", "agent-1", "alice",
                Money.of("1000.00", "USD"), Set.of("api.openai.com"),
                mandate.issuedAt(), mandate.expiresAt(), "nonce-1");
        assertThat(signer.verify(tampered, signature)).isFalse();
    }
}
