package com.tushargupta.paypulse;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Entry point for the PayPulse Digital Wallet & Payment Gateway platform.
 */
@SpringBootApplication
@EnableAsync
public class PayPulseApplication {

    public static void main(String[] args) {
        SpringApplication.run(PayPulseApplication.class, args);
    }
}
