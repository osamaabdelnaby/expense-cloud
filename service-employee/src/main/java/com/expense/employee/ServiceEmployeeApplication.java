package com.expense.employee;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Employee service entry point.
 *
 * <p>Scans the whole {@code com.expense} base package so the shared
 * {@code GlobalExceptionHandler} from expense-common is registered.
 */
@SpringBootApplication(scanBasePackages = "com.expense")
@EnableDiscoveryClient
@EnableCaching
@MapperScan("com.expense.employee.mapper")
public class ServiceEmployeeApplication {

    public static void main(String[] args) {
        SpringApplication.run(ServiceEmployeeApplication.class, args);
    }
}
