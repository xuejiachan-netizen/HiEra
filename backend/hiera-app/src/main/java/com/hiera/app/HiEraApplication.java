package com.hiera.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

import com.hiera.api.config.HieraConfiguration;
import com.hiera.api.config.PolicyConfiguration;

/** HiEra application entry point. Runs on the configured port (see application.yml). */
@SpringBootApplication(scanBasePackages = "com.hiera")
@Import({HieraConfiguration.class, PolicyConfiguration.class})
public class HiEraApplication {

    public static void main(String[] args) {
        SpringApplication.run(HiEraApplication.class, args);
    }
}
