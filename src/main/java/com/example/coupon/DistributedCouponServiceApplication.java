package com.example.coupon;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@SpringBootApplication
@EnableJpaAuditing
public class DistributedCouponServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(DistributedCouponServiceApplication.class, args);
    }
}
