package com.wireapproval.platform.config;

import com.wireapproval.platform.integrations.VendorDirectoryGateway;
import com.wireapproval.platform.integrations.VersionedGatewaySelector;
import com.wireapproval.platform.persistence.DynamoWireApprovalRepository;
import com.wireapproval.platform.persistence.InMemoryWireApprovalRepository;
import com.wireapproval.platform.persistence.WireApprovalRepository;
import com.wireapproval.shared.domain.VendorProfile;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.sfn.SfnClient;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

@Configuration
public class PlatformConfig {
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    @Primary
    VendorDirectoryGateway activeVendorDirectoryGateway(List<VendorDirectoryGateway> candidates) {
        VendorDirectoryGateway selected = VersionedGatewaySelector.selectLatest(candidates);
        return new VendorDirectoryGateway() {
            @Override
            public Optional<VendorProfile> findVendor(String vendorId) {
                return selected.findVendor(vendorId);
            }

            @Override
            public List<VendorProfile> listVendors() {
                return selected.listVendors();
            }

            @Override
            public void seedVendors() {
                selected.seedVendors();
            }
        };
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
                        .allowedHeaders(
                                "content-type",
                                "x-user-id",
                                "x-user-role",
                                "x-tenant-id",
                                "authorization",
                                "idempotency-key");
            }
        };
    }
}
