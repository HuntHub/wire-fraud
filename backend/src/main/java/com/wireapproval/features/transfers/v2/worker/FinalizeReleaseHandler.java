package com.wireapproval.features.transfers.v2.worker;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;

import java.util.Map;

public class FinalizeReleaseHandler implements RequestHandler<Map<String, Object>, Map<String, Object>> {
    @Override
    public Map<String, Object> handleRequest(Map<String, Object> input, Context context) {
        String transferId = Inputs.required(input, "transferId");
        WorkerRuntime.workflow().finalizeRelease(transferId);
        return Map.of("transferId", transferId, "status", "APPROVED_FOR_RELEASE");
    }
}
