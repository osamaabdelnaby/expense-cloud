package com.expense.claim;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

import java.io.File;

/**
 * Claim orchestrator entry point.
 *
 * <p>Scans the whole {@code com.expense} base package so the shared
 * {@code GlobalExceptionHandler} from expense-common is registered, enables
 * Feign clients for the employee / budget providers, and registers the mapper
 * package.
 */
@SpringBootApplication(scanBasePackages = "com.expense")
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.expense.claim.feign")
@MapperScan("com.expense.claim.mapper")
public class ServiceClaimApplication {

    public static void main(String[] args) {
        // Keep Sentinel's JUL log files inside the service workspace instead of the
        // default shared ${user.home}/logs/csp directory. When a stale/locked
        // sentinel-record .lck file lingers there, DateFileLogHandler fails to
        // initialise, which poisons Sentinel's ContextUtil (<clinit> fails once and is
        // never retried). The SentinelWebInterceptor then throws NoClassDefFoundError on
        // every inbound request and GlobalExceptionHandler turns it into
        // "System error, please try again later" — breaking the whole service.
        if (System.getProperty("csp.sentinel.log.dir") == null) {
            System.setProperty("csp.sentinel.log.dir",
                    System.getProperty("user.dir") + File.separator + "logs" + File.separator + "sentinel");
        }
        SpringApplication.run(ServiceClaimApplication.class, args);
    }
}
