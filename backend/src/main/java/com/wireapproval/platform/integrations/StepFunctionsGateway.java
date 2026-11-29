package com.wireapproval.platform.integrations;

import java.util.Map;

public interface StepFunctionsGateway {
    String startExecution(String transferId);

    void sendSuccess(String taskToken, Map<String, Object> output);

    void sendFailure(String taskToken, String error, String cause);
}
