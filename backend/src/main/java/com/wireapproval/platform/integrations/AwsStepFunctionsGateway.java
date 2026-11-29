package com.wireapproval.platform.integrations;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import software.amazon.awssdk.services.sfn.SfnClient;
import software.amazon.awssdk.services.sfn.model.ExecutionAlreadyExistsException;
import software.amazon.awssdk.services.sfn.model.StartExecutionRequest;

import java.util.Map;

public class AwsStepFunctionsGateway implements StepFunctionsGateway {
    private final SfnClient sfn;
    private final ObjectMapper objectMapper;
    private final String stateMachineArn;

    public AwsStepFunctionsGateway(SfnClient sfn, ObjectMapper objectMapper, String stateMachineArn) {
        if (stateMachineArn == null || stateMachineArn.isBlank()) {
            throw new IllegalStateException("State machine ARN is not set.");
        }
        this.sfn = sfn;
        this.objectMapper = objectMapper;
        this.stateMachineArn = stateMachineArn;
    }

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
}
