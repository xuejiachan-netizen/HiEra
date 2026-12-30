package com.hiera.app;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

/** E-commerce application entry point. Runs on the configured port (see application.yml). */
@SpringBootApplication(scanBasePackages = "com.hiera")
@ComponentScan(basePackages = "com.hiera")
@MapperScan("com.hiera.data.mapper")
public class HiEraApplication {

    public static void main(String[] args) {
        SpringApplication.run(HiEraApplication.class, args);
    }
}
