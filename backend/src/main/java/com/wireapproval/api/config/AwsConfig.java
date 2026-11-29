package com.wireapproval.api.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wireapproval.persistence.DynamoWireApprovalRepository;
import com.wireapproval.persistence.WireApprovalRepository;
import com.wireapproval.service.RiskScoringService;
import com.wireapproval.service.StepFunctionsGateway;
import com.wireapproval.service.TransferWorkflowService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.sfn.SfnClient;
import software.amazon.awssdk.services.sfn.model.ExecutionAlreadyExistsException;
import software.amazon.awssdk.services.sfn.model.StartExecutionRequest;

import java.time.Clock;
import java.util.Map;

@Configuration
public class AwsConfig {
    @Bean
    DynamoDbClient dynamoDbClient() {
        return DynamoDbClient.create();
    }

    @Bean
    SfnClient sfnClient() {
        return SfnClient.create();
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    RiskScoringService riskScoringService() {
        return new RiskScoringService();
    }

    @Bean
    WireApprovalRepository wireApprovalRepository(DynamoDbClient dynamo) {
        return new DynamoWireApprovalRepository(dynamo, System.getenv("TABLE_NAME"));
    }

    @Bean
    StepFunctionsGateway stepFunctionsGateway(SfnClient sfn, ObjectMapper objectMapper) {
        String stateMachineArn = System.getenv("STATE_MACHINE_ARN");
        if (stateMachineArn == null || stateMachineArn.isBlank()) {
            throw new IllegalStateException("STATE_MACHINE_ARN is not set.");
        }
        return new StepFunctionsGateway() {
            @Override
            public String startExecution(String transferId) {
                String input;
                try {
                    input = objectMapper.writeValueAsString(Map.of("transferId", transferId));
                } catch (JsonProcessingException ex) {
                    throw new IllegalStateException("Could not encode the execution input.", ex);
                }
                try {
                    return sfn.startExecution(StartExecutionRequest.builder()
                            .stateMachineArn(stateMachineArn)
                            .name(transferId)
                            .input(input)
                            .build()).executionArn();
                } catch (ExecutionAlreadyExistsException ex) {
                    return stateMachineArn.replace(":stateMachine:", ":execution:") + ":" + transferId;
                }
            }

            @Override
            public void sendSuccess(String taskToken, Map<String, Object> output) {
                String body;
                try {
                    body = objectMapper.writeValueAsString(output);
                } catch (JsonProcessingException ex) {
                    throw new IllegalStateException("Could not encode the task success output.", ex);
                }
                sfn.sendTaskSuccess(request -> request.taskToken(taskToken).output(body));
            }

            @Override
            public void sendFailure(String taskToken, String error, String cause) {
                sfn.sendTaskFailure(request -> request.taskToken(taskToken).error(error).cause(cause));
            }
        };
    }

    @Bean
    TransferWorkflowService transferWorkflowService(
            WireApprovalRepository repository,
            StepFunctionsGateway stepFunctions,
            RiskScoringService riskScoring,
            Clock clock,
            ObjectMapper objectMapper
    ) {
        return new TransferWorkflowService(repository, stepFunctions, riskScoring, clock, objectMapper);
    }
}
