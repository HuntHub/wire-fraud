package com.wireapproval.features.transfers.v1;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wireapproval.platform.integrations.AwsStepFunctionsGateway;
import com.wireapproval.platform.integrations.StepFunctionsArnResolver;
import com.wireapproval.platform.integrations.StepFunctionsGateway;
import com.wireapproval.platform.integrations.VendorDirectoryGateway;
import com.wireapproval.platform.integrations.VersionedGatewaySelector;
import com.wireapproval.platform.persistence.WireApprovalRepository;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.sfn.SfnClient;

import java.time.Clock;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class TransfersSliceConfig {
    private final TransferWorkflowService workflow;
    private final LocalStepFunctionsGateway localGateway;

    public TransfersSliceConfig(
            WireApprovalRepository repository,
            VendorDirectoryGateway vendorDirectory,
            Optional<SfnClient> sfnClient,
            Environment environment,
            Clock clock,
            ObjectMapper objectMapper
    ) {
        if (environment.acceptsProfiles(Profiles.of("local"))) {
            AtomicReference<TransferWorkflowService> ref = new AtomicReference<>();
            LocalStepFunctionsGateway local = new LocalStepFunctionsGateway(repository, ref::get);
            TransferWorkflowService localService = new TransferWorkflowService(
                    repository,
                    vendorDirectory,
                    local,
                    new RiskScoringService(),
                    clock,
                    objectMapper);
            ref.set(localService);
            this.localGateway = local;
            this.workflow = localService;
        } else {
            String versionTag = VersionedGatewaySelector.extractVersionTag(getClass());
            SfnClient sfn = sfnClient.orElseThrow(
                    () -> new IllegalStateException("SfnClient is required when profile is not local."));
            StepFunctionsGateway awsGateway = new AwsStepFunctionsGateway(
                    sfn,
                    objectMapper,
                    StepFunctionsArnResolver.resolve(versionTag));
            this.localGateway = null;
            this.workflow = new TransferWorkflowService(
                    repository,
                    vendorDirectory,
                    awsGateway,
                    new RiskScoringService(),
                    clock,
                    objectMapper);
        }
    }

    public TransferWorkflowService workflow() {
        return workflow;
    }

    public void awaitLocalWorkflowIdle() throws InterruptedException {
        if (localGateway != null) {
            localGateway.awaitIdle();
        }
    }
}
