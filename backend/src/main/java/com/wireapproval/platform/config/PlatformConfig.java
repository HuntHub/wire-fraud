package com.wireapproval.platform.config;

import com.wireapproval.platform.persistence.DynamoWireApprovalRepository;
import com.wireapproval.platform.persistence.InMemoryWireApprovalRepository;
import com.wireapproval.platform.persistence.WireApprovalRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.sfn.SfnClient;

import java.time.Clock;

@Configuration
public class PlatformConfig {
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    @Profile("!local")
    DynamoDbClient dynamoDbClient() {
        return DynamoDbClient.create();
    }

    @Bean
    @Profile("!local")
    SfnClient sfnClient() {
        return SfnClient.create();
    }

    @Bean
    @Profile("!local")
    WireApprovalRepository dynamoWireApprovalRepository(DynamoDbClient dynamo) {
        return new DynamoWireApprovalRepository(dynamo, System.getenv("TABLE_NAME"));
    }

    @Bean
    @Profile("local")
    InMemoryWireApprovalRepository inMemoryWireApprovalRepository() {
        return new InMemoryWireApprovalRepository();
    }

    @Bean
    @Profile("local")
    WebMvcConfigurer localCorsConfigurer() {
        return new WebMvcConfigurer() {
            @Override
            public void addCorsMappings(CorsRegistry registry) {
                registry.addMapping("/**")
                        .allowedOrigins("*")
                        .allowedMethods("GET", "POST", "OPTIONS")
                        .allowedHeaders("content-type", "x-user-id", "x-user-role", "idempotency-key");
            }
        };
    }
}
