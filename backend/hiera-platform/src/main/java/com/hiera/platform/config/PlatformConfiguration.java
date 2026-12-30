package com.hiera.platform.config;

import com.hiera.common.id.SnowflakeId;
import com.hiera.data.mapper.OutboxEventMapper;
import com.hiera.platform.outbox.OutboxWriter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

/** Platform beans: shared ID generator and outbox persistence. */
@Configuration
@EnableScheduling
public class PlatformConfiguration {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public SnowflakeId snowflakeId(Clock clock) {
        return new SnowflakeId(1L, clock);
    }

    @Bean
    public OutboxWriter outboxWriter(OutboxEventMapper mapper) {
        return new OutboxWriter(mapper);
    }
}
