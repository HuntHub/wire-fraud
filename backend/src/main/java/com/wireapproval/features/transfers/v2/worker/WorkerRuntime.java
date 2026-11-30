package com.wireapproval.features.transfers.v2.worker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wireapproval.features.transfers.v2.RiskScoringService;
import com.wireapproval.features.transfers.v2.TransferWorkflowService;
import com.wireapproval.platform.integrations.StepFunctionsGateway;
import com.wireapproval.platform.integrations.VendorDirectoryGateway;
import com.wireapproval.platform.persistence.DynamoWireApprovalRepository;
import com.wireapproval.platform.persistence.WireApprovalRepository;
import com.wireapproval.shared.domain.VendorProfile;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class WorkerRuntime {
    private static final TransferWorkflowService WORKFLOW = build();

    private WorkerRuntime() {
    }

    public static TransferWorkflowService workflow() {
        return WORKFLOW;
    }

    private static TransferWorkflowService build() {
        WireApprovalRepository repository = new DynamoWireApprovalRepository(
                DynamoDbClient.create(),
                System.getenv("TABLE_NAME"));
        VendorDirectoryGateway readOnlyVendors = new VendorDirectoryGateway() {
            @Override
            public Optional<VendorProfile> findVendor(String vendorId) {
                if (vendorId == null || vendorId.isBlank()) {
                    return Optional.empty();
                }
                return repository.findVendor(vendorId);
            }

            @Override
            public List<VendorProfile> listVendors() {
                throw new IllegalStateException("Workers do not list vendors.");
            }

            @Override
            public void seedVendors() {
                throw new IllegalStateException("Workers do not seed vendors.");
            }
        };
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
                repository,
                readOnlyVendors,
                unused,
                new RiskScoringService(),
                Clock.systemUTC(),
                new ObjectMapper());
    }
}
