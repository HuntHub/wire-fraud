package com.wireapproval.worker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wireapproval.persistence.DynamoWireApprovalRepository;
import com.wireapproval.service.RiskScoringService;
import com.wireapproval.service.StepFunctionsGateway;
import com.wireapproval.service.TransferWorkflowService;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

import java.time.Clock;
import java.util.Map;

public final class WorkerRuntime {
    private static final TransferWorkflowService WORKFLOW = build();

    private WorkerRuntime() {
    }

    public static TransferWorkflowService workflow() {
        return WORKFLOW;
    }

    private static TransferWorkflowService build() {
        StepFunctionsGateway unused = new StepFunctionsGateway() {
            @Override
            public String startExecution(String transferId) {
                throw new IllegalStateException("Workers do not start executions.");
            }

            @Override
            public void sendSuccess(String taskToken, Map<String, Object> output) {
                throw new IllegalStateException("Workers do not resume task tokens.");
            }

            @Override
            public void sendFailure(String taskToken, String error, String cause) {
                throw new IllegalStateException("Workers do not fail task tokens.");
            }
        };
        return new TransferWorkflowService(
                new DynamoWireApprovalRepository(DynamoDbClient.create(), System.getenv("TABLE_NAME")),
                unused,
                new RiskScoringService(),
                Clock.systemUTC(),
                new ObjectMapper());
    }
}
