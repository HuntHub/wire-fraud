package com.wireapproval.features.transfers.v1;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wireapproval.platform.integrations.AwsStepFunctionsGateway;
import com.wireapproval.platform.integrations.StepFunctionsGateway;
import com.wireapproval.platform.integrations.VendorDirectoryGateway;
import com.wireapproval.platform.persistence.WireApprovalRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import software.amazon.awssdk.services.sfn.SfnClient;

import java.time.Clock;

@Configuration
public class TransfersV1Config {
    @Bean("transfersV1RiskScoringService")
    RiskScoringService transfersV1RiskScoringService() {
        return new RiskScoringService();
    }

    @Bean("transfersV1StepFunctionsGateway")
    @Profile("!local")
    StepFunctionsGateway transfersV1AwsStepFunctionsGateway(SfnClient sfn, ObjectMapper objectMapper) {
        String arn = System.getenv("STATE_MACHINE_ARN_V1");
        if (arn == null || arn.isBlank()) {
            arn = System.getenv("STATE_MACHINE_ARN");
        }
        return new AwsStepFunctionsGateway(sfn, objectMapper, arn);
    }

    @Bean("transfersV1StepFunctionsGateway")
    @Profile("local")
    LocalStepFunctionsGateway transfersV1LocalStepFunctionsGateway(
            WireApprovalRepository repository,
            @Qualifier("transfersV1WorkflowService") ObjectProvider<TransferWorkflowService> workflowProvider
    ) {
        return new LocalStepFunctionsGateway(repository, workflowProvider::getObject);
    }

    @Bean("transfersV1WorkflowService")
    TransferWorkflowService transfersV1WorkflowService(
            WireApprovalRepository repository,
            VendorDirectoryGateway vendorDirectory,
            @Qualifier("transfersV1StepFunctionsGateway") StepFunctionsGateway stepFunctions,
            @Qualifier("transfersV1RiskScoringService") RiskScoringService riskScoring,
            Clock clock,
            ObjectMapper objectMapper
    ) {
        return new TransferWorkflowService(repository, vendorDirectory, stepFunctions, riskScoring, clock, objectMapper);
    }
}
