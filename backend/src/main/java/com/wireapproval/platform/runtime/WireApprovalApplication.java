package com.wireapproval.platform.runtime;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;

@SpringBootApplication
@ComponentScan(
        basePackages = "com.wireapproval",
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class
)
public class WireApprovalApplication {
    public static void main(String[] args) {
        SpringApplication.run(WireApprovalApplication.class, args);
    }
}
