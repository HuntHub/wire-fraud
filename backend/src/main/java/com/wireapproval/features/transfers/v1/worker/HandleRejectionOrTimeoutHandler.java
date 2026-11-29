package com.wireapproval.features.transfers.v1.worker;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;

import java.util.Map;

public class HandleRejectionOrTimeoutHandler implements RequestHandler<Map<String, Object>, Map<String, Object>> {
    @Override
    public Map<String, Object> handleRequest(Map<String, Object> input, Context context) {
        String transferId = Inputs.required(input, "transferId");
        String errorName = Inputs.errorName(input, "");
        String cause = Inputs.errorCause(input, "");
        WorkerRuntime.workflow().handleRejectionOrTimeout(transferId, errorName, cause);
        return Map.of("transferId", transferId, "error", errorName);
    }
}
