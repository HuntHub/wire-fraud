package com.wireapproval.worker;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;

import java.util.Map;

public class HandleRejectionOrTimeoutHandler implements RequestHandler<Map<String, Object>, Map<String, Object>> {
    @Override
    public Map<String, Object> handleRequest(Map<String, Object> input, Context context) {
        String transferId = Inputs.required(input, "transferId");
        Map<String, Object> error = Inputs.error(input);
        String errorName = error.get("Error") == null ? "" : error.get("Error").toString();
        String cause = error.get("Cause") == null ? "" : error.get("Cause").toString();
        WorkerRuntime.workflow().handleRejectionOrTimeout(transferId, errorName, cause);
        return Map.of("transferId", transferId, "error", errorName);
    }
}
