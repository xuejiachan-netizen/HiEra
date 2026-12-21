package com.hiera.api.config;

import com.hiera.common.model.Money;
import com.hiera.policy.Policy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Set;

/** Demo tenant policy. Real policies are loaded per tenant from the database. */
@Configuration
public class PolicyConfiguration {

    @Bean
    public Policy demoTenantPolicy() {
        return new Policy(
                "demo",
                1,
                Money.of("100.00", "USD"),
                Money.of("1000.00", "USD"),
                Money.of("10000.00", "USD"),
                Set.of("api.openai.com", "*.amazonaws.com", "stripe.com"),
                Money.of("50.00", "USD"),
                List.of("team-finance"),
                7200,
                true);
    }
}
