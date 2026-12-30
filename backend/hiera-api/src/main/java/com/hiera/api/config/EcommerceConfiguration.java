package com.hiera.api.config;

import com.hiera.api.persistence.JdbcLedger;
import com.hiera.ledger.InMemoryLedger;
import com.hiera.ledger.Ledger;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import java.time.Clock;

/** Wires the retained hash-chained ledger to PostgreSQL. */
@Configuration
@EnableTransactionManagement
public class EcommerceConfiguration {

    @Bean
    public Ledger ledger(ObjectProvider<JdbcTemplate> jdbcProvider, Clock clock) {
        JdbcTemplate jdbc = jdbcProvider.getIfAvailable();
        return jdbc != null ? new JdbcLedger(jdbc, clock) : new InMemoryLedger(clock);
    }
}
