package com.wireapproval.features.transfers.v2.worker;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;

import java.util.Map;

public class QuarantineHandler implements RequestHandler<Map<String, Object>, Map<String, Object>> {
    @Override
    public Map<String, Object> handleRequest(Map<String, Object> input, Context context) {
        String transferId = Inputs.required(input, "transferId");
        String errorName = Inputs.errorName(input, "UnknownError");
        String cause = Inputs.errorCause(input, "Workflow reached quarantine without a structured error.");
        WorkerRuntime.workflow().quarantine(transferId, errorName, cause);
        return Map.of("transferId", transferId, "status", "QUARANTINED");
    }
}
