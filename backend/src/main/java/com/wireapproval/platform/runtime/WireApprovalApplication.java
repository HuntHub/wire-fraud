package com.wireapproval.platform.runtime;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "com.wireapproval")
public class WireApprovalApplication {
    public static void main(String[] args) {
        SpringApplication.run(WireApprovalApplication.class, args);
    }
}
