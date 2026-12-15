package com.expense.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * API gateway entry point.
 *
 * <p>Runs on the reactive (WebFlux) stack. Note that {@code com.expense} is
 * deliberately NOT component-scanned here: only the static {@code JwtUtil} from
 * expense-common is used, and the servlet-oriented shared beans
 * ({@code GlobalExceptionHandler}) must not be registered in a reactive context.
 */
@SpringBootApplication
@EnableDiscoveryClient
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
